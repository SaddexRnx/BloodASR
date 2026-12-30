"""Puts page.html into page.blood, so the program is one file."""
s = open("asr/page.html", encoding="utf-8").read()
assert '"""' not in s
s = s.replace("\\", "\\\\").replace("$", "$$").replace('"', '\\"').replace("\n", "\\n")
open("asr/page.blood", "w", encoding="utf-8").write('namespace asr\n\n/// Made from page.html by tools/page.py.\nconst PAGE: str = "' + s + '"\n')
