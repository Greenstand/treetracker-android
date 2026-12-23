"""Compare the compiled debug classes of two checkouts, instruction by instruction.

Usage:
    python3 compare_bytecode.py <checkout-a> <checkout-b>

Both checkouts must have been compiled from clean with `./gradlew :app:compileDebugKotlin`
(a clean checkout each, e.g. `git worktree add`: an incremental build makes the Compose compiler
read `$stable` fields where a clean build inlines the value, which shows up as false differences).

Prints how many instructions differ and what kind each difference is. The only kinds a
comment-only change may produce are the ones Compose derives from source positions:
source-information strings, trace names with a line number, and group keys.
Exits 1 if any other difference is found.
"""
import collections
import pathlib
import re
import subprocess
import sys

CLASSES = "app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
CONSTANT = re.compile(r"^\s+\d+: (?:ldc_w|ldc)\s+#\d+\s+// (int|String) (.*)$")
INVOKED = re.compile(r"// \w+ (\S+?):\(")
POSITION_KEYED = (
    "androidx/compose/runtime/ComposerKt.sourceInformationMarkerStart",
    "androidx/compose/runtime/Composer.startReplaceGroup",
    "androidx/compose/runtime/Composer.startRestartGroup",
    "androidx/compose/runtime/Composer.startMovableGroup",
)


def disassemble(checkout):
    root = pathlib.Path(checkout) / CLASSES
    names = sorted(str(p.relative_to(root)) for p in root.rglob("*.class"))
    lines = []
    for start in range(0, len(names), 200):
        result = subprocess.run(
            ["javap", "-c", "-p", "-constants", *names[start:start + 200]],
            cwd=root, capture_output=True, text=True, check=True,
        )
        lines.extend(result.stdout.split("\n"))
    return names, lines


def main():
    names_a, a = disassemble(sys.argv[1])
    names_b, b = disassemble(sys.argv[2])
    if names_a != names_b:
        print("different sets of classes")
        return 1
    if len(a) != len(b):
        print(f"different instruction counts: {len(a)} lines against {len(b)}")
        return 1
    kinds = collections.Counter()
    unexplained = []
    for index, (x, y) in enumerate(zip(a, b)):
        if x == y:
            continue
        mx, my = CONSTANT.match(x), CONSTANT.match(y)
        if not (mx and my and mx.group(1) == my.group(1)):
            unexplained.append((x, y))
        elif mx.group(1) == "String":
            mask = lambda text: re.sub(r"\d+", "N", text)
            if mask(mx.group(2)) == mask(my.group(2)):
                kinds["string that differs only in line numbers or offsets"] += 1
            else:
                unexplained.append((x, y))
        else:
            following = next((line for line in a[index + 1:index + 12] if "invoke" in line), "")
            target = INVOKED.search(following)
            if target and target.group(1) in POSITION_KEYED:
                kinds["source-position key passed to " + target.group(1).split(".")[-1]] += 1
            else:
                unexplained.append((x, y))
    print(f"{len(names_a)} classes, {len(a)} disassembly lines")
    for kind, count in kinds.most_common():
        print(f"{count}\t{kind}")
    print(f"{len(unexplained)}\tother differences")
    for x, y in unexplained[:20]:
        print("  ", x.strip(), "|", y.strip())
    return 1 if unexplained else 0


if __name__ == "__main__":
    sys.exit(main())
