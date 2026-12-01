/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

import com.sun.source.doctree.DeprecatedTree;
import com.sun.source.doctree.DocCommentTree;
import com.sun.source.doctree.DocTree;
import com.sun.source.doctree.LinkTree;
import com.sun.source.doctree.ParamTree;
import com.sun.source.doctree.ReturnTree;
import com.sun.source.doctree.ThrowsTree;
import com.sun.source.util.DocTrees;

import jdk.javadoc.doclet.Doclet;
import jdk.javadoc.doclet.DocletEnvironment;
import jdk.javadoc.doclet.Reporter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;

/**
 * The doclet behind {@code ./gradlew apiDocs}: reads the public Stein Loader API (the sources the
 * task passes: api, api.event, api.draw, api.helpers; never spi) and writes build/docs/api.json,
 * the machine-readable reference the Stein site renders.
 *
 * <p>For every package, type and member: kind, signature, the first sentence, the full comment as
 * Markdown, parameters, return, exceptions, {@code @Experimental} version and deprecation (with the
 * replacement its {@code @deprecated} tag links to). Every event class also carries its {@code
 * EventContract} and the area of the catalog it belongs to. Next to the reference it puts the
 * steinmod.json fields (docs/reference/steinmod.json) and the Bridge's rewritten-targets table.
 *
 * <p>The output depends only on the sources and those files: sorted, no dates, so a build that
 * changed nothing writes the same bytes.
 */
public final class ApiDocs implements Doclet {

    private static final String EXPERIMENTAL = "dev.xavier.stein.loader.api.Experimental";
    private static final String CONTRACT = "dev.xavier.stein.loader.api.event.EventContract";
    private static final String CANCELLABLE = "dev.xavier.stein.loader.api.event.CancellableEvent";
    private static final String EVENT_PACKAGE = "dev.xavier.stein.loader.api.event";

    private final Map<String, String> options = new TreeMap<>();
    private Reporter reporter;
    private DocTrees trees;
    private Elements elements;
    private Types types;
    private ApiDocsComments comments;
    private Set<TypeElement> documented;
    private boolean failed;

    @Override
    public void init(Locale locale, Reporter reporter) {
        this.reporter = reporter;
    }

    @Override
    public String getName() {
        return "ApiDocs";
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latest();
    }

    @Override
    public Set<? extends Option> getSupportedOptions() {
        Set<Option> set = new LinkedHashSet<>();
        for (String[] o :
                new String[][] {
                    {"--out", "the api.json to write"},
                    {"--structure", "docs/reference/structure.json (package titles, event areas)"},
                    {"--steinmod", "docs/reference/steinmod.json (the manifest's fields)"},
                    {"--targets", "the Bridge's rewritten-targets.json"},
                    {"--loader-version", "the Loader version being built"}
                }) {
            set.add(new Value(o[0], o[1]));
        }
        return set;
    }

    /** A doclet option with one argument, stored in {@link #options}. */
    private final class Value implements Option {
        private final String name;
        private final String description;

        Value(String name, String description) {
            this.name = name;
            this.description = description;
        }

        @Override
        public int getArgumentCount() {
            return 1;
        }

        @Override
        public String getDescription() {
            return description;
        }

        @Override
        public Kind getKind() {
            return Kind.STANDARD;
        }

        @Override
        public List<String> getNames() {
            return List.of(name);
        }

        @Override
        public String getParameters() {
            return "<value>";
        }

        @Override
        public boolean process(String option, List<String> arguments) {
            options.put(name, arguments.get(0));
            return true;
        }
    }

    @Override
    public boolean run(DocletEnvironment env) {
        trees = env.getDocTrees();
        elements = env.getElementUtils();
        types = env.getTypeUtils();
        documented =
                ElementFilter.typesIn(env.getIncludedElements()).stream()
                        .filter(t -> visible(t) && enclosingVisible(t))
                        .collect(Collectors.toCollection(LinkedHashSet::new));
        comments = new ApiDocsComments(trees, this::address);
        try {
            Map<String, Object> structure = readObject("--structure");
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("format", 1L);
            root.put("loader", options.getOrDefault("--loader-version", ""));
            root.put("packages", packages(map(structure.get("packages"))));
            root.put("eventAreas", eventAreas(list(structure.get("eventAreas"))));
            root.put("steinmod", readObject("--steinmod"));
            root.put("rewrittenTargets", targets());
            fillAreas(root);
            if (failed) {
                return false;
            }
            Path out = Path.of(options.get("--out"));
            Files.createDirectories(out.getParent());
            String json = ApiDocsJson.write(root);
            warnOtherProjects(json);
            Files.writeString(out, json, StandardCharsets.UTF_8);
            return true;
        } catch (IOException | RuntimeException e) {
            reporter.print(Diagnostic.Kind.ERROR, "api.json: " + e);
            return false;
        }
    }

    /**
     * The reference is published on the site, which names no other client, loader or mod: a comment
     * that does (comparing an event with another loader's) is listed as a warning, with the text
     * around it, so it can be reworded at the source. Resource-pack folder names stay.
     */
    private void warnOtherProjects(String json) {
        java.util.regex.Matcher m =
                java.util.regex.Pattern.compile(
                                "(?i)(?<![\\w/])(forge|fabric|optifine|lunar|badlion|sodium)(?![\\w/])")
                        .matcher(json);
        Set<String> seen = new LinkedHashSet<>();
        while (m.find()) {
            int a = Math.max(0, m.start() - 50);
            int b = Math.min(json.length(), m.end() + 30);
            seen.add(json.substring(a, b).replaceAll("\\s+", " "));
        }
        for (String s : seen) {
            reporter.print(Diagnostic.Kind.WARNING, "names another project: ..." + s + "...");
        }
    }

    // ---- packages and types ----

    private List<Object> packages(Map<String, Object> described) {
        Map<String, List<TypeElement>> byPackage = new TreeMap<>();
        for (TypeElement t : documented) {
            byPackage.computeIfAbsent(packageOf(t), k -> new ArrayList<>()).add(t);
        }
        List<Object> out = new ArrayList<>();
        for (Map.Entry<String, List<TypeElement>> p : byPackage.entrySet()) {
            Map<String, Object> d = map(described.get(p.getKey()));
            if (d.isEmpty()) {
                error("docs/reference/structure.json has no entry for package " + p.getKey());
            }
            PackageElement pe = elements.getPackageElement(p.getKey());
            DocCommentTree dc = trees.getDocCommentTree(pe);
            Map<String, Object> pkg = new LinkedHashMap<>();
            pkg.put("name", p.getKey());
            pkg.put("title", d.getOrDefault("title", p.getKey()));
            String body = comments.body(pe, dc);
            pkg.put(
                    "summary",
                    dc != null ? comments.summary(pe, dc) : d.getOrDefault("summary", ""));
            pkg.put("description", body.isEmpty() ? d.getOrDefault("description", "") : body);
            List<TypeElement> ts = new ArrayList<>(p.getValue());
            ts.sort(Comparator.comparing(ApiDocs::nestedName));
            List<Object> typeList = new ArrayList<>();
            for (TypeElement t : ts) {
                typeList.add(type(t));
            }
            pkg.put("types", typeList);
            out.add(pkg);
        }
        for (String name : described.keySet()) {
            if (!byPackage.containsKey(name)) {
                error("docs/reference/structure.json describes " + name + ", which has no API");
            }
        }
        return out;
    }

    private Map<String, Object> type(TypeElement t) {
        DocCommentTree dc = trees.getDocCommentTree(t);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", nestedName(t));
        m.put("qualifiedName", t.getQualifiedName().toString());
        m.put("kind", kind(t));
        if (t.getEnclosingElement() instanceof TypeElement outer) {
            m.put("enclosing", nestedName(outer));
        }
        m.put("signature", typeSignature(t));
        m.put("summary", comments.summary(t, dc));
        m.put("description", comments.body(t, dc));
        putCommon(m, t, dc);
        List<String> inherits = new ArrayList<>();
        for (TypeMirror s : types.directSupertypes(t.asType())) {
            String a = address(types.asElement(s));
            if (a != null) {
                inherits.add(a);
            }
        }
        if (!inherits.isEmpty()) {
            m.put("inherits", inherits);
        }
        Map<String, Object> contract = contract(t);
        if (contract != null) {
            m.put("contract", contract);
        }
        Map<String, String> refs = new TreeMap<>();
        if (t.getSuperclass().getKind() == TypeKind.DECLARED) {
            refs(t.getSuperclass(), refs);
        }
        t.getInterfaces().forEach(i -> refs(i, refs));
        if (!refs.isEmpty()) {
            m.put("refs", refs);
        }
        m.put("members", members(t));
        return m;
    }

    private List<Object> members(TypeElement t) {
        List<Element> constants = new ArrayList<>();
        List<Element> fields = new ArrayList<>();
        List<Element> ctors = new ArrayList<>();
        List<Element> methods = new ArrayList<>();
        for (Element e : t.getEnclosedElements()) {
            if (!memberVisible(t, e)) {
                continue;
            }
            switch (e.getKind()) {
                case ENUM_CONSTANT -> constants.add(e); // declaration order: it is the ordinal
                case FIELD -> fields.add(e);
                case CONSTRUCTOR -> ctors.add(e);
                case METHOD -> methods.add(e);
                default -> {}
            }
        }
        Comparator<Element> byAnchor = Comparator.comparing(this::anchor);
        fields.sort(byAnchor);
        ctors.sort(byAnchor);
        methods.sort(byAnchor);
        List<Object> out = new ArrayList<>();
        for (List<Element> group : List.of(constants, fields, ctors, methods)) {
            for (Element e : group) {
                out.add(member(e));
            }
        }
        return out;
    }

    private Map<String, Object> member(Element e) {
        Element source = e;
        DocCommentTree dc = trees.getDocCommentTree(e);
        if (dc == null && e instanceof ExecutableElement ex) {
            ExecutableElement inherited = overriddenWithDoc(ex);
            if (inherited != null) {
                source = inherited;
                dc = trees.getDocCommentTree(inherited);
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", memberKind(e));
        m.put(
                "name",
                e.getKind() == ElementKind.CONSTRUCTOR ? "new" : e.getSimpleName().toString());
        m.put("anchor", anchor(e));
        Map<String, String> refs = new TreeMap<>();
        m.put("signature", memberSignature(e, refs));
        m.put("summary", comments.summary(source, dc));
        m.put("description", comments.body(source, dc));
        putCommon(m, e, dc);
        if (e instanceof ExecutableElement ex) {
            executableDocs(m, ex, source, dc);
        } else if (e instanceof VariableElement v && v.getConstantValue() != null) {
            Object c = v.getConstantValue();
            m.put("value", c instanceof String s ? "\"" + s + "\"" : String.valueOf(c));
        }
        if (!refs.isEmpty()) {
            m.put("refs", refs);
        }
        return m;
    }

    /** Parameters, return and exceptions of a method or constructor. */
    private void executableDocs(
            Map<String, Object> m, ExecutableElement ex, Element source, DocCommentTree dc) {
        Map<String, String> paramDocs = new LinkedHashMap<>();
        String returns = null;
        List<Object> throwsList = new ArrayList<>();
        if (dc != null) {
            for (DocTree tag : dc.getBlockTags()) {
                if (tag instanceof ParamTree p && !p.isTypeParameter()) {
                    paramDocs.put(
                            p.getName().getName().toString(),
                            comments.markdown(source, dc, p.getDescription()));
                } else if (tag instanceof ReturnTree r) {
                    returns = comments.markdown(source, dc, r.getDescription());
                } else if (tag instanceof ThrowsTree th) {
                    Map<String, Object> x = new LinkedHashMap<>();
                    x.put("type", ApiDocsComments.refLabel(th.getExceptionName()));
                    x.put("description", comments.markdown(source, dc, th.getDescription()));
                    throwsList.add(x);
                }
            }
        }
        List<Object> params = new ArrayList<>();
        List<? extends VariableElement> ps = ex.getParameters();
        for (int k = 0; k < ps.size(); k++) {
            VariableElement p = ps.get(k);
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("name", p.getSimpleName().toString());
            pm.put("type", typeName(p.asType(), ex.isVarArgs() && k == ps.size() - 1));
            pm.put("description", paramDocs.getOrDefault(p.getSimpleName().toString(), ""));
            params.add(pm);
        }
        m.put("params", params);
        if (ex.getKind() == ElementKind.METHOD && ex.getReturnType().getKind() != TypeKind.VOID) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("type", typeName(ex.getReturnType(), false));
            r.put("description", returns == null ? "" : returns);
            m.put("returns", r);
        }
        if (!throwsList.isEmpty()) {
            m.put("throws", throwsList);
        }
        if (ex.getDefaultValue() != null) {
            m.put("default", ex.getDefaultValue().toString());
        }
    }

    /** The {@code @Experimental} version and the deprecation, for a type or a member. */
    private void putCommon(Map<String, Object> m, Element e, DocCommentTree dc) {
        String since = experimentalSince(e);
        if (since != null) {
            m.put("since", since);
        }
        if (!elements.isDeprecated(e)) {
            return;
        }
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("forRemoval", forRemoval(e));
        String text = "";
        if (dc != null) {
            for (DocTree tag : dc.getBlockTags()) {
                if (tag instanceof DeprecatedTree dt) {
                    text = comments.markdown(e, dc, dt.getBody());
                    for (DocTree b : dt.getBody()) {
                        if (b instanceof LinkTree l) {
                            Element to = comments.resolve(e, dc, l.getReference());
                            String a = to == null ? null : address(to);
                            if (a != null) {
                                d.put("replacement", a);
                                d.put(
                                        "replacementLabel",
                                        ApiDocsComments.refLabel(l.getReference()));
                                break;
                            }
                        }
                    }
                }
            }
        }
        d.put("text", text);
        m.put("deprecated", d);
    }

    // ---- events ----

    private Map<String, Object> contract(TypeElement t) {
        AnnotationMirror a = annotation(t, CONTRACT);
        if (a == null) {
            return null;
        }
        Map<String, Object> c = new LinkedHashMap<>();
        Map<String, AnnotationValue> values = new TreeMap<>();
        elements.getElementValuesWithDefaults(a)
                .forEach((k, v) -> values.put(k.getSimpleName().toString(), v));
        c.put("phase", enumName(values.get("phase")));
        List<Object> caps = new ArrayList<>();
        caps.add("OBSERVE");
        Object capList = values.get("capabilities").getValue();
        if (capList instanceof List<?> l) {
            for (Object v : l) {
                String cap = enumName((AnnotationValue) v);
                if (!caps.contains(cap)) {
                    caps.add(cap);
                }
            }
        }
        c.put("capabilities", caps);
        c.put("chain", enumName(values.get("chain")));
        c.put("thread", enumName(values.get("thread")));
        c.put("cancellable", isSubtype(t, CANCELLABLE));
        c.put("area", "");
        return c;
    }

    /**
     * The areas of the events catalog: each lists top-level classes of the event package; every
     * event class (one with an {@code EventContract}, or nested in such a class) must be in exactly
     * one area, so a new event cannot reach a release without a place in the catalog.
     */
    private List<Object> eventAreas(List<Object> areas) {
        Map<String, List<TypeElement>> byTop = new TreeMap<>();
        for (TypeElement t : documented) {
            if (packageOf(t).equals(EVENT_PACKAGE) && annotation(t, CONTRACT) != null) {
                byTop.computeIfAbsent(topName(t), k -> new ArrayList<>()).add(t);
            }
        }
        Map<String, String> areaOf = new TreeMap<>();
        List<Object> out = new ArrayList<>();
        for (Object o : areas) {
            Map<String, Object> area = map(o);
            String id = String.valueOf(area.get("id"));
            List<Object> events = new ArrayList<>();
            for (Object n : list(area.get("events"))) {
                String name = String.valueOf(n);
                List<TypeElement> ts = byTop.get(name);
                if (ts == null) {
                    error("event area " + id + " lists " + name + ", which is not an event class");
                    continue;
                }
                if (areaOf.put(name, id) != null) {
                    error(name + " is in more than one event area");
                }
                ts.stream()
                        .sorted(Comparator.comparing(ApiDocs::nestedName))
                        .forEach(t -> events.add(address(t)));
            }
            Map<String, Object> a = new LinkedHashMap<>();
            a.put("id", id);
            a.put("title", area.getOrDefault("title", id));
            a.put("description", area.getOrDefault("description", ""));
            a.put("events", events);
            out.add(a);
        }
        for (String top : byTop.keySet()) {
            if (!areaOf.containsKey(top)) {
                error(
                        "event "
                                + top
                                + " is in no area of docs/reference/structure.json (eventAreas)");
            }
        }
        return out;
    }

    /** Fills the area of each event's contract, once the areas are known. */
    private static void fillAreas(Map<String, Object> root) {
        Map<String, String> area = new TreeMap<>();
        for (Object o : list(root.get("eventAreas"))) {
            Map<String, Object> a = map(o);
            for (Object e : list(a.get("events"))) {
                area.put(String.valueOf(e), String.valueOf(a.get("id")));
            }
        }
        for (Object p : list(root.get("packages"))) {
            for (Object t : list(map(p).get("types"))) {
                Map<String, Object> type = map(t);
                Map<String, Object> c = map(type.get("contract"));
                if (!c.isEmpty()) {
                    String address = "api:" + map(p).get("name") + "/" + type.get("name");
                    c.put("area", area.getOrDefault(address, ""));
                }
            }
        }
    }

    // ---- the files next to the reference ----

    private Map<String, Object> targets() throws IOException {
        String path = options.get("--targets");
        List<Object> rows = new ArrayList<>(list(ApiDocsJson.parse(read(path))));
        rows.sort(
                Comparator.comparing((Object r) -> String.valueOf(map(r).get("mcp")))
                        .thenComparing(r -> String.valueOf(map(r).get("desc")))
                        .thenComparing(r -> String.valueOf(map(r).get("owner"))));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("source", "steinbridge/rewritten-targets.json");
        m.put("targets", rows);
        return m;
    }

    private Map<String, Object> readObject(String option) throws IOException {
        return map(ApiDocsJson.parse(read(options.get(option))));
    }

    private static String read(String path) throws IOException {
        if (path == null) {
            throw new IOException("a doclet option is missing");
        }
        return Files.readString(Path.of(path), StandardCharsets.UTF_8);
    }

    // ---- addresses and names ----

    /** The {@code api:} address of a documented element, or null. */
    String address(Element e) {
        if (e instanceof TypeElement t) {
            return documented.contains(t) ? "api:" + packageOf(t) + "/" + nestedName(t) : null;
        }
        if (e instanceof PackageElement p) {
            String name = p.getQualifiedName().toString();
            return documented.stream().anyMatch(t -> packageOf(t).equals(name))
                    ? "api:" + name
                    : null;
        }
        if (e != null
                && e.getEnclosingElement() instanceof TypeElement owner
                && documented.contains(owner)
                && memberVisible(owner, e)) {
            return "api:" + packageOf(owner) + "/" + anchor(e);
        }
        return null;
    }

    /** The member's anchor: {@code Type:name} or {@code Type:name(Param,Types)}. */
    private String anchor(Element e) {
        String owner = nestedName((TypeElement) e.getEnclosingElement());
        if (!(e instanceof ExecutableElement ex)) {
            return owner + ":" + e.getSimpleName();
        }
        String name =
                ex.getKind() == ElementKind.CONSTRUCTOR ? "new" : ex.getSimpleName().toString();
        String params =
                ex.getParameters().stream()
                        .map(p -> simpleNames(types.erasure(p.asType()).toString()))
                        .map(s -> s.replace("[]", "..."))
                        .collect(Collectors.joining(","));
        return owner + ":" + name + "(" + params + ")";
    }

    static String nestedName(TypeElement t) {
        String name = t.getSimpleName().toString();
        Element outer = t.getEnclosingElement();
        return outer instanceof TypeElement o ? nestedName(o) + "." + name : name;
    }

    private static String topName(TypeElement t) {
        Element outer = t.getEnclosingElement();
        return outer instanceof TypeElement o ? topName(o) : t.getSimpleName().toString();
    }

    private String packageOf(TypeElement t) {
        return elements.getPackageOf(t).getQualifiedName().toString();
    }

    /** Qualified names as simple ones: {@code java.util.List<java.lang.String>} → List<String>. */
    static String simpleNames(String s) {
        return s.replaceAll("(?<![\\w$.])(?:[a-z_$][\\w$]*\\.)+(?=[A-Z])", "");
    }

    private String typeName(TypeMirror t, boolean varargs) {
        String s = simpleNames(t.toString());
        return varargs && s.endsWith("[]") ? s.substring(0, s.length() - 2) + "..." : s;
    }

    /** Every documented type a signature mentions, simple name → address (for linking it). */
    private void refs(TypeMirror t, Map<String, String> out) {
        if (t instanceof DeclaredType d) {
            String a = address(d.asElement());
            if (a != null) {
                out.put(nestedName((TypeElement) d.asElement()), a);
            }
            d.getTypeArguments().forEach(arg -> refs(arg, out));
        } else if (t instanceof ArrayType a) {
            refs(a.getComponentType(), out);
        } else if (t instanceof WildcardType w) {
            if (w.getExtendsBound() != null) {
                refs(w.getExtendsBound(), out);
            }
            if (w.getSuperBound() != null) {
                refs(w.getSuperBound(), out);
            }
        }
    }

    // ---- signatures ----

    private String typeSignature(TypeElement t) {
        StringBuilder b = new StringBuilder(modifiers(t, t));
        b.append(
                switch (t.getKind()) {
                    case INTERFACE -> "interface ";
                    case ENUM -> "enum ";
                    case RECORD -> "record ";
                    case ANNOTATION_TYPE -> "@interface ";
                    default -> "class ";
                });
        b.append(nestedName(t));
        if (!t.getTypeParameters().isEmpty()) {
            b.append(typeParameters(t.getTypeParameters()));
        }
        TypeMirror sup = t.getSuperclass();
        if (t.getKind() == ElementKind.CLASS
                && sup.getKind() == TypeKind.DECLARED
                && !sup.toString().equals("java.lang.Object")) {
            b.append(" extends ").append(simpleNames(sup.toString()));
        }
        List<String> ifaces =
                t.getInterfaces().stream().map(i -> simpleNames(i.toString())).toList();
        if (!ifaces.isEmpty() && t.getKind() != ElementKind.ANNOTATION_TYPE) {
            b.append(t.getKind() == ElementKind.INTERFACE ? " extends " : " implements ");
            b.append(String.join(", ", ifaces));
        }
        return b.toString();
    }

    private String memberSignature(Element e, Map<String, String> refs) {
        TypeElement owner = (TypeElement) e.getEnclosingElement();
        if (e.getKind() == ElementKind.ENUM_CONSTANT) {
            return e.getSimpleName().toString();
        }
        StringBuilder b = new StringBuilder(modifiers(owner, e));
        if (e instanceof VariableElement v) {
            refs(v.asType(), refs);
            return b.append(typeName(v.asType(), false))
                    .append(' ')
                    .append(v.getSimpleName())
                    .toString();
        }
        ExecutableElement ex = (ExecutableElement) e;
        if (!ex.getTypeParameters().isEmpty()) {
            b.append(typeParameters(ex.getTypeParameters())).append(' ');
        }
        if (ex.getKind() == ElementKind.CONSTRUCTOR) {
            b.append(owner.getSimpleName());
        } else {
            refs(ex.getReturnType(), refs);
            b.append(typeName(ex.getReturnType(), false)).append(' ').append(ex.getSimpleName());
        }
        List<String> params = new ArrayList<>();
        List<? extends VariableElement> ps = ex.getParameters();
        for (int k = 0; k < ps.size(); k++) {
            refs(ps.get(k).asType(), refs);
            params.add(
                    typeName(ps.get(k).asType(), ex.isVarArgs() && k == ps.size() - 1)
                            + " "
                            + ps.get(k).getSimpleName());
        }
        b.append('(').append(String.join(", ", params)).append(')');
        if (!ex.getThrownTypes().isEmpty()) {
            b.append(" throws ");
            b.append(
                    ex.getThrownTypes().stream()
                            .map(x -> simpleNames(x.toString()))
                            .collect(Collectors.joining(", ")));
        }
        if (ex.getDefaultValue() != null) {
            b.append(" default ").append(ex.getDefaultValue());
        }
        return b.toString();
    }

    private String typeParameters(List<? extends Element> params) {
        List<String> out = new ArrayList<>();
        for (Element p : params) {
            String bounds =
                    ((javax.lang.model.element.TypeParameterElement) p)
                            .getBounds().stream()
                                    .map(x -> simpleNames(x.toString()))
                                    .filter(x -> !x.equals("Object"))
                                    .collect(Collectors.joining(" & "));
            out.add(p.getSimpleName() + (bounds.isEmpty() ? "" : " extends " + bounds));
        }
        return "<" + String.join(", ", out) + ">";
    }

    /** The modifiers a reader needs: no implicit ones (an interface's public abstract). */
    private static String modifiers(TypeElement owner, Element e) {
        boolean inInterface =
                owner.getKind() == ElementKind.INTERFACE
                        || owner.getKind() == ElementKind.ANNOTATION_TYPE;
        StringBuilder b = new StringBuilder();
        for (Modifier m : e.getModifiers()) {
            boolean implicit =
                    (inInterface && e != owner && (m == Modifier.PUBLIC || m == Modifier.ABSTRACT))
                            || (inInterface
                                    && e.getKind() == ElementKind.FIELD
                                    && (m == Modifier.STATIC || m == Modifier.FINAL))
                            || (e instanceof TypeElement t
                                    && t.getKind() == ElementKind.INTERFACE
                                    && m == Modifier.ABSTRACT)
                            || (e instanceof TypeElement t2
                                    && (t2.getKind() == ElementKind.ENUM
                                            || t2.getKind() == ElementKind.RECORD)
                                    && (m == Modifier.FINAL || m == Modifier.STATIC));
            if (!implicit
                    && m != Modifier.NATIVE
                    && m != Modifier.SYNCHRONIZED
                    && m != Modifier.STRICTFP
                    && m != Modifier.TRANSIENT
                    && m != Modifier.VOLATILE) {
                b.append(m).append(' ');
            }
        }
        return b.toString();
    }

    private static String kind(TypeElement t) {
        return switch (t.getKind()) {
            case INTERFACE -> "interface";
            case ENUM -> "enum";
            case RECORD -> "record";
            case ANNOTATION_TYPE -> "annotation";
            default -> "class";
        };
    }

    private static String memberKind(Element e) {
        return switch (e.getKind()) {
            case ENUM_CONSTANT -> "enumConstant";
            case FIELD -> "field";
            case CONSTRUCTOR -> "constructor";
            default -> "method";
        };
    }

    // ---- what is API ----

    private static boolean visible(Element e) {
        return e.getModifiers().contains(Modifier.PUBLIC)
                || e.getModifiers().contains(Modifier.PROTECTED);
    }

    private static boolean enclosingVisible(TypeElement t) {
        Element outer = t.getEnclosingElement();
        return !(outer instanceof TypeElement o) || (visible(o) && enclosingVisible(o));
    }

    /** A member mods can use: public, or protected in a class they can extend; never implicit. */
    private boolean memberVisible(TypeElement owner, Element e) {
        if (elements.getOrigin(e) != Elements.Origin.EXPLICIT) {
            return false;
        }
        Set<Modifier> mods = e.getModifiers();
        boolean inInterface =
                owner.getKind() == ElementKind.INTERFACE
                        || owner.getKind() == ElementKind.ANNOTATION_TYPE;
        if (mods.contains(Modifier.PRIVATE)) {
            return false;
        }
        if (inInterface || mods.contains(Modifier.PUBLIC)) {
            return true;
        }
        return mods.contains(Modifier.PROTECTED) && !owner.getModifiers().contains(Modifier.FINAL);
    }

    private ExecutableElement overriddenWithDoc(ExecutableElement m) {
        TypeElement owner = (TypeElement) m.getEnclosingElement();
        List<TypeMirror> queue = new ArrayList<>(types.directSupertypes(owner.asType()));
        while (!queue.isEmpty()) {
            TypeMirror s = queue.remove(0);
            if (!(types.asElement(s) instanceof TypeElement st)) {
                continue;
            }
            for (ExecutableElement c : ElementFilter.methodsIn(st.getEnclosedElements())) {
                if (elements.overrides(m, c, owner) && trees.getDocCommentTree(c) != null) {
                    return c;
                }
            }
            queue.addAll(types.directSupertypes(s));
        }
        return null;
    }

    private boolean isSubtype(TypeElement t, String name) {
        TypeElement target = elements.getTypeElement(name);
        return target != null
                && types.isSubtype(types.erasure(t.asType()), types.erasure(target.asType()));
    }

    private String experimentalSince(Element e) {
        AnnotationMirror a = annotation(e, EXPERIMENTAL);
        if (a == null) {
            return null;
        }
        for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> v :
                a.getElementValues().entrySet()) {
            if (v.getKey().getSimpleName().contentEquals("since")) {
                return String.valueOf(v.getValue().getValue());
            }
        }
        return null;
    }

    private boolean forRemoval(Element e) {
        AnnotationMirror a = annotation(e, "java.lang.Deprecated");
        if (a == null) {
            return false;
        }
        for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> v :
                a.getElementValues().entrySet()) {
            if (v.getKey().getSimpleName().contentEquals("forRemoval")) {
                return Boolean.TRUE.equals(v.getValue().getValue());
            }
        }
        return false;
    }

    private static AnnotationMirror annotation(Element e, String name) {
        for (AnnotationMirror a : e.getAnnotationMirrors()) {
            if (((TypeElement) a.getAnnotationType().asElement())
                    .getQualifiedName()
                    .contentEquals(name)) {
                return a;
            }
        }
        return null;
    }

    private static String enumName(AnnotationValue v) {
        return v == null ? "" : ((VariableElement) v.getValue()).getSimpleName().toString();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return o instanceof Map<?, ?> m ? (Map<String, Object>) m : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object o) {
        return o instanceof List<?> l ? (List<Object>) l : new ArrayList<>();
    }

    private void error(String message) {
        failed = true;
        reporter.print(Diagnostic.Kind.ERROR, message);
    }
}
