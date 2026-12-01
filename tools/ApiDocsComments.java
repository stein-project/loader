/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

import com.sun.source.doctree.DocCommentTree;
import com.sun.source.doctree.DocTree;
import com.sun.source.doctree.EndElementTree;
import com.sun.source.doctree.EntityTree;
import com.sun.source.doctree.LinkTree;
import com.sun.source.doctree.LiteralTree;
import com.sun.source.doctree.ReferenceTree;
import com.sun.source.doctree.StartElementTree;
import com.sun.source.doctree.TextTree;
import com.sun.source.doctree.ValueTree;
import com.sun.source.util.DocTreePath;
import com.sun.source.util.DocTrees;
import com.sun.source.util.TreePath;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Function;

import javax.lang.model.element.Element;
import javax.lang.model.element.VariableElement;

/**
 * Turns Javadoc comment trees into the Markdown text of api.json: paragraphs, bold and italic,
 * lists, {@code <pre>} blocks as fenced code, {@code {@code}} as inline code and {@code {@link}} as
 * a link to {@code api:<package>/<Type>[#<anchor>]} (the site resolves it to its own pages; a link
 * to something outside the documented API becomes inline code).
 */
final class ApiDocsComments {

    private final DocTrees trees;
    private final Function<Element, String> target;

    /**
     * @param target the {@code api:} address of a documented element, or null for anything else
     */
    ApiDocsComments(DocTrees trees, Function<Element, String> target) {
        this.trees = trees;
        this.target = target;
    }

    /** The comment's main text, or "" without a comment. */
    String body(Element e, DocCommentTree dc) {
        return dc == null ? "" : markdown(e, dc, dc.getFullBody());
    }

    /** The first sentence, or "". */
    String summary(Element e, DocCommentTree dc) {
        return dc == null ? "" : markdown(e, dc, dc.getFirstSentence());
    }

    /** Some doc trees (a block tag's description) as Markdown. */
    String markdown(Element e, DocCommentTree dc, List<? extends DocTree> trees) {
        Writer w = new Writer(e, dc);
        for (DocTree t : trees) {
            w.tree(t);
        }
        return tidy(w.out.toString());
    }

    /** The element a reference in this comment points to, or null. */
    Element resolve(Element e, DocCommentTree dc, ReferenceTree ref) {
        TreePath path = trees.getPath(e);
        if (path == null) {
            return null;
        }
        return trees.getElement(DocTreePath.getPath(path, dc, ref));
    }

    /** One pass over a comment: the Markdown so far, and whether we are in a {@code <pre>}. */
    private final class Writer {
        final StringBuilder out = new StringBuilder();
        final Element e;
        final DocCommentTree dc;
        final Deque<Boolean> lists = new ArrayDeque<>(); // true: numbered
        boolean pre;
        String href;

        Writer(Element e, DocCommentTree dc) {
            this.e = e;
            this.dc = dc;
        }

        void tree(DocTree t) {
            switch (t.getKind()) {
                case TEXT -> text(((TextTree) t).getBody());
                case ENTITY -> text(entity(((EntityTree) t).getName().toString()));
                case CODE -> code(((LiteralTree) t).getBody().getBody());
                case LITERAL -> text(((LiteralTree) t).getBody().getBody());
                case LINK, LINK_PLAIN -> link((LinkTree) t);
                case VALUE -> value((ValueTree) t);
                case START_ELEMENT -> start((StartElementTree) t);
                case END_ELEMENT -> end(((EndElementTree) t).getName().toString().toLowerCase());
                case INHERIT_DOC, COMMENT -> {}
                default -> text(t.toString());
            }
        }

        void text(String s) {
            if (pre) {
                out.append(s);
            } else {
                out.append(escape(s.replaceAll("\\s+", " ")));
            }
        }

        void code(String s) {
            if (pre) {
                out.append(s);
                return;
            }
            String body = s.replaceAll("\\s+", " ").strip();
            String tick = body.contains("`") ? "``" : "`";
            out.append(tick).append(body.startsWith("`") ? " " : "").append(body);
            out.append(body.endsWith("`") ? " " : "").append(tick);
        }

        void link(LinkTree l) {
            String label = l.getLabel().isEmpty() ? null : inline(l.getLabel());
            String shown = label != null ? label : "`" + refLabel(l.getReference()) + "`";
            Element to = resolve(e, dc, l.getReference());
            String address = to == null ? null : target.apply(to);
            if (pre) {
                out.append(label != null ? label : refLabel(l.getReference()));
            } else if (address == null) {
                out.append(label != null ? label : shown);
            } else {
                out.append('[').append(shown).append("](").append(address).append(')');
            }
        }

        void value(ValueTree v) {
            Element to = v.getReference() == null ? e : resolve(e, dc, v.getReference());
            Object c = to instanceof VariableElement ve ? ve.getConstantValue() : null;
            code(c instanceof String s ? "\"" + s + "\"" : String.valueOf(c));
        }

        void start(StartElementTree s) {
            String name = s.getName().toString().toLowerCase();
            switch (name) {
                case "p" -> out.append("\n\n");
                case "b", "strong" -> out.append("**");
                case "i", "em" -> out.append('*');
                case "code", "tt" -> out.append('`');
                case "br" -> out.append("\\\n");
                case "ul", "ol" -> {
                    lists.push(name.equals("ol"));
                    out.append("\n\n");
                }
                case "li" -> {
                    out.append('\n').append("  ".repeat(Math.max(0, lists.size() - 1)));
                    out.append(Boolean.TRUE.equals(lists.peek()) ? "1. " : "- ");
                }
                case "pre" -> {
                    pre = true;
                    out.append("\n\n```java\n");
                }
                case "a" -> {
                    href = null;
                    for (DocTree a : s.getAttributes()) {
                        String at = a.toString();
                        if (at.startsWith("href=")) {
                            href = at.substring(5).replaceAll("^[\"']|[\"']$", "");
                        }
                    }
                    if (href != null) {
                        out.append('[');
                    }
                }
                default -> {}
            }
        }

        void end(String name) {
            switch (name) {
                case "b", "strong" -> out.append("**");
                case "i", "em" -> out.append('*');
                case "code", "tt" -> out.append('`');
                case "ul", "ol" -> {
                    lists.poll();
                    out.append("\n\n");
                }
                case "pre" -> {
                    pre = false;
                    int open = out.lastIndexOf("```java\n") + "```java\n".length();
                    String code = dedent(out.substring(open));
                    out.setLength(open);
                    out.append(code).append("\n```\n\n");
                }
                case "a" -> {
                    if (href != null) {
                        out.append("](").append(href).append(')');
                        href = null;
                    }
                }
                default -> {}
            }
        }

        String inline(List<? extends DocTree> label) {
            Writer w = new Writer(e, dc);
            for (DocTree t : label) {
                w.tree(t);
            }
            return w.out.toString().strip();
        }
    }

    /** How a reference reads as text: {@code Events#on} becomes {@code Events.on}. */
    static String refLabel(ReferenceTree r) {
        String s = r.getSignature();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        return ApiDocs.simpleNames(s.replace('#', '.'));
    }

    private static String entity(String name) {
        return switch (name) {
            case "lt" -> "<";
            case "gt" -> ">";
            case "amp" -> "&";
            case "quot" -> "\"";
            case "apos" -> "'";
            case "nbsp" -> " ";
            default -> {
                if (name.startsWith("#x") || name.startsWith("#X")) {
                    yield String.valueOf((char) Integer.parseInt(name.substring(2), 16));
                }
                if (name.startsWith("#")) {
                    yield String.valueOf((char) Integer.parseInt(name.substring(1)));
                }
                yield "&" + name + ";";
            }
        };
    }

    /** Escapes the characters Markdown would read as marks in plain text. */
    private static String escape(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int k = 0; k < s.length(); k++) {
            char c = s.charAt(k);
            if ("\\`*_[]<>".indexOf(c) >= 0) {
                b.append('\\');
            }
            b.append(c);
        }
        return b.toString();
    }

    /** A code block without its common indentation and without blank first and last lines. */
    private static String dedent(String code) {
        String[] lines = code.replace("\r", "").split("\n", -1);
        int min = Integer.MAX_VALUE;
        for (String l : lines) {
            if (!l.isBlank()) {
                min = Math.min(min, l.length() - l.stripLeading().length());
            }
        }
        StringBuilder b = new StringBuilder();
        for (String l : lines) {
            b.append(l.isBlank() ? "" : l.substring(min == Integer.MAX_VALUE ? 0 : min));
            b.append('\n');
        }
        return b.toString().replaceAll("^\\n+", "").replaceAll("\\s+$", "");
    }

    /** Trims every line outside code blocks and keeps at most one blank line between blocks. */
    private static String tidy(String md) {
        StringBuilder b = new StringBuilder();
        boolean fence = false;
        for (String l : md.split("\n", -1)) {
            if (l.startsWith("```")) {
                fence = !fence;
                b.append(l).append('\n');
            } else if (fence) {
                b.append(l).append('\n');
            } else {
                // A list item keeps its indentation (nesting); any other line starts flush.
                String t = l.stripTrailing();
                b.append(t.stripLeading().matches("(- |1\\. ).*") ? t : t.stripLeading());
                b.append('\n');
            }
        }
        return b.toString().replaceAll("\n{3,}", "\n\n").strip();
    }
}
