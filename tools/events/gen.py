"""Generates the typed event classes and the dispatcher's posting methods from catalog.py.

How to regenerate (from the Loader repository root, Python 3):

    python tools/events/gen.py
    ./gradlew spotlessApply

It writes, under src/main/java/dev/xavier/stein/loader/api/event: one class per entry of catalog.py
(a single event, or a holder with its phases), Bus.java (the posting methods, after Bus.head.java)
and spi/EventBus.java (their abstract declarations, after EventBus.head.java). The other files of
that package (Event, Events, Point, the contract annotations...) are written by hand. To add or
change an event, edit catalog.py and regenerate; never edit the generated files. The output is
byte-for-byte the committed sources once spotlessApply has formatted it. An optional argument
writes to another folder instead.
"""
import os
import sys
import textwrap

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from catalog import CATALOG, IMPORTS  # noqa: E402

REPO = os.path.dirname(os.path.dirname(HERE))
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    REPO, "src", "main", "java", "dev", "xavier", "stein", "loader", "api", "event")
PKG = "dev.xavier.stein.loader.api.event"
HEADER = """/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */
"""
PRIMS = {"int", "float", "boolean", "char", "byte[]", "long", "double"}
FLAG = {"OWNED": "Point.OWNED", "TIMED": "Point.TIMED", "SESSION": "Point.SESSION", "DRAWS": "Point.DRAWS"}
PROF = {"TICK": 0, "HUD": 1, "HUD_ELEMENTS": 2, "WORLD": 3, "SCREEN": 4, "INPUT": 5, "EVENTS": 6, "HOOKS": 7}
CHAIN_TXT = {
    "ALL": "every listener hears it, even after one cancels",
    "CHAIN": "each listener gets the value the one before it left; a cancel ends the chain",
    "FIRST_WINS": "the first listener that cancels ends it; the ones after it do not hear it",
}
THREAD_TXT = {
    "GAME": "the game thread",
    "NETWORK": "the network thread",
    "CHUNK_BUILD": "the chunk build threads, several at once",
    "SHUTDOWN": "the Loader's shutdown thread",
}


def wrap(text, indent):
    """Javadoc body lines: paragraphs separated by blank lines become <p>."""
    out = []
    paras = text.split("\n\n")
    for i, p in enumerate(paras):
        p = " ".join(p.split())
        if i > 0:
            p = "<p>" + p
        lines = textwrap.wrap(p, 100 - indent - 3, break_long_words=False, break_on_hyphens=False)
        if i > 0:
            out.append(" " * indent + " *")
        out += [" " * indent + " * " + l for l in lines]
    return out


def camel(s):
    return s[0].lower() + s[1:]


def jtype_imports(t):
    base = t.replace("[]", "").split("<")[0]
    found = set()
    if base in IMPORTS:
        found.add(IMPORTS[base])
    if "<" in t:
        inner = t[t.index("<") + 1:-1]
        if inner in IMPORTS:
            found.add(IMPORTS[inner])
    return found


def is_obj(t):
    return t not in PRIMS or t.endswith("[]")


def class_body(e, cls, indent, nested):
    """The body of one point's class (fields, POINT, accessors)."""
    ind = " " * indent
    sup = "CancellableEvent" if e["cancel"] else "Event"
    lines = []
    caps = ", ".join("Capability." + c for c in e["caps"])
    contract = ["phase = Phase." + e["phase"]]
    if caps:
        contract.append("capabilities = " + ("{" + caps + "}" if len(e["caps"]) > 1 else caps))
    contract.append("chain = Chain." + e["chain"])
    if e["thread"] != "GAME":
        contract.append("thread = EventThread." + e["thread"])
    doc = e["doc"]
    ph = {"PRE": "Fires before the game acts", "POST": "Fires after the game acted",
          "AT": "Fires when the game reaches this point"}[e["phase"]]
    ch = {"ALL": "every listener hears it" + (", even after one cancels" if e["cancel"] else ""),
          "CHAIN": "each listener gets the value the one before it left"
          + ("; a cancel ends the chain" if e["cancel"] else ""),
          "FIRST_WINS": "the first listener that cancels ends it: the ones after it do not hear it"}[e["chain"]]
    doc += "\n\n<b>Contract.</b> " + ph + ", on " + THREAD_TXT[e["thread"]] + "; " + ch + "."
    lines.append(ind + "/**")
    lines += wrap(doc, indent)
    lines.append(ind + " */")
    lines.append(ind + '@Experimental(since = "0.2.0")')
    lines.append(ind + "@EventContract(" + ", ".join(contract) + ")")
    lines.append(ind + "public " + ("static " if nested else "") + "final class " + cls + " extends " + sup + " {")
    lines.append("")
    flags = " | ".join(FLAG[f] for f in e["flags"]) or "0"
    qual = e["qual"]
    lines.append(ind + "    static final Point<" + qual + "> POINT =")
    lines.append(ind + "            new Point<>(" + qual + ".class, " + qual + "::new, " + flags + ", Profiler.Phase." + e["prof"] + ".ordinal());")
    lines.append("")
    for (t, n, m, d) in e["fields"]:
        lines.append(ind + "    " + t + " " + n + ";")
    if e["name"] == "BlockModelSelect":
        lines.append(ind + "    boolean hidden;")
    if e["fields"]:
        lines.append("")
    lines.append(ind + "    " + cls + "() {}")
    lines.append("")
    if e["fields"]:
        params = ", ".join(t + " " + n for (t, n, m, d) in e["fields"])
        lines.append(ind + "    void set(" + params + ") {")
        for (t, n, m, d) in e["fields"]:
            lines.append(ind + "        this." + n + " = " + n + ";")
        if e["name"] == "BlockModelSelect":
            lines.append(ind + "        this.hidden = false;")
        lines.append(ind + "    }")
        lines.append("")
    refs = [n for (t, n, m, d) in e["fields"] if is_obj(t)]
    if refs:
        # Point.end calls it: a reused event object keeps no world, chunk or entity alive.
        lines.append(ind + "    @Override")
        lines.append(ind + "    void clear() {")
        for n in refs:
            lines.append(ind + "        this." + n + " = null;")
        lines.append(ind + "    }")
        lines.append("")
    for (t, n, m, d) in e["fields"]:
        lines.append(ind + "    /** Returns " + d + ". */")
        lines.append(ind + "    public " + t + " " + n + "() {")
        lines.append(ind + "        return " + n + ";")
        lines.append(ind + "    }")
        lines.append("")
        if m:
            lines.append(ind + "    /** Sets " + d + ". */")
            lines.append(ind + "    public void " + n + "(" + t + " " + n + ") {")
            lines.append(ind + "        this." + n + " = " + n + ";")
            lines.append(ind + "    }")
            lines.append("")
    if e["extra"]:
        for l in e["extra"].strip("\n").split("\n"):
            lines.append((ind + l) if l.strip() else "")
        lines.append("")
    while lines[-1] == "":
        lines.pop()
    lines.append(ind + "}")
    return lines


def write_file(name, body, imports):
    imps = sorted(imports)
    game = [i for i in imps if i.startswith("net.")]
    java = [i for i in imps if i.startswith("java.")]
    out = [HEADER, "package " + PKG + ";", "", "import dev.xavier.stein.loader.api.Experimental;", "import dev.xavier.stein.loader.api.Profiler;", ""]
    if game:
        out += ["import " + i + ";" for i in game] + [""]
    if java:
        out += ["import " + i + ";" for i in java] + [""]
    out += body
    with open(os.path.join(OUT, name + ".java"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out) + "\n")


POINTS = []  # (qualified class, method name, event dict)

for item in CATALOG:
    if "holder" in item:
        h = item["holder"]
        imports = set()
        body = ["/**"] + wrap(item["doc"], 0) + [" */", '@Experimental(since = "0.2.0")',
                                                 "public final class " + h + " {", "",
                                                 "    private " + h + "() {}"]
        for ph in item["phases"]:
            ph["qual"] = h + "." + ph["name"]
            for (t, n, m, d) in ph["fields"]:
                imports |= jtype_imports(t)
            body.append("")
            body += class_body(ph, ph["name"], 4, True)
            POINTS.append((ph["qual"], camel(h) + ph["name"], ph))
        if item.get("extra"):
            body.append("")
            body += item["extra"].strip(chr(10)).split(chr(10))
        body.append("}")
        write_file(h, body, imports)
    else:
        item["qual"] = item["name"]
        imports = set()
        for (t, n, m, d) in item["fields"]:
            imports |= jtype_imports(t)
        write_file(item["name"], class_body(item, item["name"], 0, False), imports)
        POINTS.append((item["name"], camel(item["name"]), item))

# ---- posting methods: signature and body ----

CUSTOM = {
    "ScreenOpen": ("Object", "screenOpen(GuiScreen current, GuiScreen screen)",
                   ["e.set(current, screen);", "p.post(e);", "return e.cancelled ? KEEP_SCREEN : e.screen;"],
                   "screen"),
    "BlockModelSelect": ("Object", "blockModelSelect(IBlockAccess world, IBlockState state, BlockPos pos, IBakedModel model)",
                         ["e.set(world, state, pos, model);", "p.post(e);", "return e.hidden ? HIDDEN_BLOCK : e.model;"],
                         "model"),
    "MouseLook": ("boolean", "mouseLook(float[] turn)",
                  ["e.set(turn[0], turn[1]);", "p.post(e);", "turn[0] = e.yaw;", "turn[1] = e.pitch;",
                   "return e.cancelled;"], "false"),
    "CameraSetup": ("void", "cameraSetup(float[] angles, float partialTicks)",
                    ["e.set(angles[0], angles[1], angles[2], partialTicks);", "p.post(e);", "angles[0] = e.yaw;",
                     "angles[1] = e.pitch;", "angles[2] = e.roll;"], None),
    "TitleReceived": ("boolean", "titleReceived(String[] texts, int[] times)",
                      ["e.set(texts[0], texts[1], times[0], times[1], times[2]);", "p.post(e);",
                       "texts[0] = e.title;", "texts[1] = e.subtitle;", "times[0] = e.fadeIn;",
                       "times[1] = e.stay;", "times[2] = e.fadeOut;", "return e.cancelled;"], "false"),
    "HitSlowdown": ("int", "hitSlowdown()",
                    ["e.set(false, false);", "p.post(e);",
                     "return (e.keepSprint ? 1 : 0) | (e.keepSprint && e.keepSpeed ? 2 : 0);"], "0"),
    "HotbarSelect": ("int", "hotbarSelect(int previous, int slot)",
                     ["e.set(previous, slot);", "p.post(e);", "return e.cancelled ? previous : e.slot;"], "slot"),
    "HurtCamera": ("float", "hurtCamera(float angle)",
                   ["e.set(angle);", "p.post(e);", "return e.cancelled ? 0.0F : e.angle;"], "angle"),
    "SprintChange": ("boolean", "sprintChange(EntityPlayerSP player, boolean sprinting)",
                     ["e.set(player, sprinting);", "p.post(e);", "return e.cancelled ? !sprinting : e.sprinting;"],
                     "sprinting"),
}

methods = []  # (javadoc ref, return type, signature, body lines, default expr)
imports_all = set()
for qual, mname, e in POINTS:
    base = e["name"] if "." not in qual else qual
    for (t, n, m, d) in e["fields"]:
        imports_all |= jtype_imports(t)
    key = qual
    if key in CUSTOM:
        ret, sig, body, default = CUSTOM[key]
        methods.append((qual, ret, sig, body, default))
        continue
    params = ", ".join(t + " " + n for (t, n, m, d) in e["fields"])
    args = ", ".join(n for (t, n, m, d) in e["fields"])
    muts = [(t, n) for (t, n, m, d) in e["fields"] if m]
    setl = ["e.set(" + args + ");"] if e["fields"] else []
    if len(muts) == 1:
        t, n = muts[0]
        ret = t
        if e["cancel"]:
            body = setl + ["p.post(e);", "return e.cancelled ? null : e." + n + ";"]
        else:
            body = setl + ["p.post(e);", "return e." + n + ";"]
        default = n
    elif len(muts) > 1:
        raise SystemExit("needs a custom post: " + qual)
    elif e["cancel"]:
        ret = "boolean"
        body = setl + ["p.post(e);", "return e.cancelled;"]
        default = "false"
    else:
        ret = "void"
        body = setl + ["p.post(e);"]
        default = None
    methods.append((qual, ret, mname + "(" + params + ")", body, default))

# EventBus (spi): abstract
spi = [HEADER, "package " + PKG + ".spi;", "", "import dev.xavier.stein.loader.api.Experimental;",
       "import dev.xavier.stein.loader.api.event.Event;", "import dev.xavier.stein.loader.api.event.EventListener;",
       "import dev.xavier.stein.loader.api.event.Subscription;",
       "import dev.xavier.stein.loader.api.event.DebugText;", "import dev.xavier.stein.loader.api.event.HudElementDraw;",
       "import dev.xavier.stein.loader.api.event.InteractBlock;", ""]
game = sorted(i for i in imports_all if i.startswith("net."))
java = sorted(i for i in imports_all | {"java.util.Set"} if i.startswith("java."))
spi += ["import " + i + ";" for i in game] + [""] + ["import " + i + ";" for i in java] + [""]
spi += open(os.path.join(HERE, "EventBus.head.java"), encoding="utf-8").read().rstrip("\n").split("\n")
for qual, ret, sig, body, default in methods:
    spi.append("")
    spi.append("    /** Fires {@link dev.xavier.stein.loader.api.event." + qual + "}. */")
    spi.append("    public abstract " + ret + " " + sig + ";")
spi.append("}")
os.makedirs(os.path.join(OUT, "spi"), exist_ok=True)
with open(os.path.join(OUT, "spi", "EventBus.java"), "w", encoding="utf-8", newline="\n") as f:
    f.write("\n".join(spi) + "\n")

# Bus (impl)
bus = [HEADER, "package " + PKG + ";", "", "import dev.xavier.stein.loader.api.event.spi.EventBus;",
       "import dev.xavier.stein.loader.api.event.spi.EventHost;", ""]
bus_java = sorted(set(java) | {"java.util.ArrayList"})  # Bus.head.java uses it
bus += ["import " + i + ";" for i in game] + [""] + ["import " + i + ";" for i in bus_java] + [""]
bus += open(os.path.join(HERE, "Bus.head.java"), encoding="utf-8").read().rstrip("\n").split("\n")
for qual, ret, sig, body, default in methods:
    bus.append("")
    bus.append("    @Override")
    bus.append("    public " + ret + " " + sig + " {")
    bus.append("        Point<" + qual + "> p = " + qual + ".POINT;")
    bus.append("        if (!p.any()) {")
    bus.append("            return" + ("" if default is None else " " + default) + ";")
    bus.append("        }")
    bus.append("        " + qual + " e = p.begin();")
    bus.append("        try {")
    for l in body:
        bus.append("            " + l)
    bus.append("        } finally {")
    bus.append("            p.end(e);")
    bus.append("        }")
    bus.append("    }")
bus.append("}")
with open(os.path.join(OUT, "Bus.java"), "w", encoding="utf-8", newline="\n") as f:
    f.write("\n".join(bus) + "\n")

print(len(POINTS), "points;", len(CATALOG), "files")
