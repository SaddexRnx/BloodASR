"""Writes the lists of languages for all the apps, from tools/languages.txt and the squeezed models.

usage: lists.py MODELS      MODELS has a <code>.small for every language that is new or has changed

A language that MODELS does not have keeps what app/languages.blood says about it.
"""
import hashlib, os, re, sys

os.chdir(os.path.dirname(os.path.abspath(__file__)) + "/..")
languages = []
for line in open("tools/languages.txt", encoding="utf-8"):
    files, name, own = (x.strip() for x in line.split("|"))
    languages.append((files.split()[2], name, own))
languages.sort(key=lambda l: l[1])

blood = open("app/languages.blood", encoding="utf-8").read()
row = re.compile(r'Language \{ code: "(.*?)", .*?at: "(.*?)", size: (\d+), hash: "(.*?)" \}')
known = {c: (at, int(size), h) for c, at, size, h in row.findall(blood)}
for code, _, _ in languages:
    path = "%s/%s.small" % (sys.argv[1], code)
    if os.path.exists(path):
        data = open(path, "rb").read()
        known[code] = ("", len(data), hashlib.sha256(data).hexdigest())
rows = [(code, name, own, *known[code]) for code, name, own in languages]

lines = ['        Language { code: "%s", name: "%s", own: "%s", at: "%s", size: %d, hash: "%s" },' % r for r in rows]
a = blood.index("fn languages() -> Vec<Language> {\n    [\n") + len("fn languages() -> Vec<Language> {\n    [\n")
blood = blood[:a] + "\n".join(lines) + "\n" + blood[blood.index("    ]\n}", a):]
open("app/languages.blood", "w", encoding="utf-8").write(re.sub(r"languages\(\)\.len\(\) == \d+", "languages().len() == %d" % len(rows), blood))

finder = re.findall(r'FINDER(?:_SIZE|_HASH)?: \w+ = "?(.*?)"?\n', blood)
with open("docs/app/languages.js", "w", encoding="utf-8") as f:
    f.write("// The languages: code, name, how it calls itself, bytes, SHA-256. Made by tools/lists.py.\nself.LANGUAGES = [\n")
    for code, name, own, at, size, h in rows:
        f.write('  ["%s", "%s", "%s", %d, "%s"],\n' % (code, name, own, size, h))
    f.write('];\nself.FINDER = [%s, "%s"];\n' % (finder[1], finder[2]))
with open("android/java/LanguageList.java", "w", encoding="utf-8") as f:
    f.write("package xyz.sdxrnx.bloodasr;\n\n/** Every language that can be fetched. Made by tools/lists.py. */\nfinal class LanguageList {\n    static final Languages.Language[] ALL = {\n")
    for code, name, own, at, size, h in rows:
        f.write('        new Languages.Language("%s", "%s", "%s", %d, "%s"),\n' % (code, name, own, size, h))
    f.write("    };\n\n    private LanguageList() {}\n}\n")

site = open("site/languages.js", encoding="utf-8").read()
a = site.index("export const MODELS = {") if "export const MODELS = {" in site else len(site)
site = site[:a] + "export const MODELS = {\n" + "".join("  %s: %d,\n" % (c, size) for c, _, _, at, size, _ in rows if not at) + "};\n"
open("site/languages.js", "w", encoding="utf-8").write(site)
print(len(rows), "languages,", sum(not r[3] for r in rows), "of them new")
