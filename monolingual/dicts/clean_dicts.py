#!/usr/bin/env python3
"""Make clean copies of Yomitan dictionaries: definitions only, no links,
no source branding, no "read more on the website" footers.

    python3 clean_dicts.py                     # every *.zip next to this script
    python3 clean_dicts.py some.zip other.zip  # just these
    python3 clean_dicts.py --strip-images ...  # also drop images (旺文社)

Writes `<name> (clean).zip` beside each input and never touches the input.
Anything already ending in "(clean).zip" is skipped.

Pixiv (full and Light): the entry keeps its own structure — the bold
«series» header, the bold ←category line, the summary list, their styles —
and loses only what is navigation: the footer (pixiv logo + "pixivで読む"),
the breadcrumb, related tags, child articles. A link becomes its text in
the same place (←衣服 stays a bold line, it just stops being clickable).
In the text, pixiv is taken OUT of a sentence rather than the sentence out
of the entry: pixivユーザー「X」氏による → 「X」氏による, pixivでは主に… →
主に…, pixivに連載 → ネット上に連載. A sentence that is only about the site
(pixivユーザーの一人。) or the wiki's housekeeping (不要記事のため白紙化) goes,
and so does an entry with nothing left. pixiv inside a name stays
(「pixivファンタジア」, 講談社×pixiv). Bare URLs, [[wiki links]] and ** go.

旺文社 (and any other dictionary): structured content is kept, but every
link is unwrapped to its text. Images are kept unless --strip-images is
given; then stroke-order and diagram images go, and a 外字 glyph image
(an inline character the font cannot show) becomes 〓.

index.json loses url / attribution / update URLs, so Yomitan never
"updates" the clean copy back into the original, and gets "(clean)" in its
title so both can be installed side by side.
"""

import argparse
import json
import re
import sys
import zipfile
from pathlib import Path

# Navigation around an article: the footer with logo + "pixivで読む", the
# breadcrumb, related tags, child articles. Pure link lists, nothing to read.
PIXIV_NAV = {
    "footer", "read-more-link", "nav-header",
    "related-tags", "related-tags-header", "related-tags-content",
    "children", "children-header", "children-content", "continue-reading",
}

P = r"(?:pixiv|ピクシブ)"
SITE = re.compile(P, re.IGNORECASE)

# A series label that only says "this is a pixiv thing": the entry goes.
SITE_SERIES = re.compile(
    rf"«{P}(?:百科事典|ユーザー名?|記事用|荒らし|タグ|絵師|小説家|の社員犬)?»", re.IGNORECASE)

# The wiki's own housekeeping: "不要記事のため白紙化", "作者はpixivを退会"…
ADMIN = re.compile(
    r"白紙化|(?:不要|荒らし|無効|誘導|自演|転送)記事|記事を新規|記事タイトル|記事作成|親記事"
    r"|百科事典で記事|退会|無関係な記事|無関連|作品と本記事|タグを付ける事が出来|リンクできません"
    rf"|削除されました|使われていないタグ|存在しないタグ|{P}百科事典")

# Rewrites that take the pixiv part out of a sentence and leave the rest
# grammatical. Order matters: the specific ones first.
# A name in quotes stays as written: 「pixiv小説表紙をつくろう！」 is a title.
PR = rf"(?<![「『【《]){P}"

REWRITES = [
    # pixivにもアカウントを持つ、日本のイラストレーター → 日本のイラストレーター
    (rf"{PR}(?:に|で)も?アカウントを(?:持つ|持っている|持ち)、?", ""),
    # 以前pixivにいたユーザー・X氏 → 以前X氏
    (rf"{PR}(?:に|で)(?:いた|活動していた)ユーザー[・、\s　]?", ""),
    # pixiv内ユーザー企画「…」 → ユーザー企画「…」
    (rf"{PR}(?:内|上)?(?:の)?(?=ユーザー企画)", ""),
    # pixivやTwitterで活動 → Twitterで活動; ピクシブユーザー及びTwitterユーザー → Twitterユーザー
    (rf"{PR}(?:ユーザー)?(?:や|及び|および|と|、|・)(?=[A-Za-zＡ-Ｚａ-ｚ])", ""),
    # X(Twitter)やピクシブにて漫画を描いている → X(Twitter)にて漫画を描いている
    (rf"(?<=[A-Za-z)）])(?:や|と|及び|および|並びに)(?:{PR})(?:など|等)?(?=で|にて|に)", ""),
    # 同人誌作家でありpixivユーザーでもある → 同人誌作家である
    (rf"であり{PR}(?:の)?ユーザーでもある", "である"),
    # pixivのユーザーの一人、X氏 → X氏
    (rf"{PR}の?ユーザーの(?:一人|1人|ひとり)[、・]?(?=[^。]{{1,30}}氏)", ""),
    # pixivユーザーであったX氏 → X氏
    (rf"{PR}ユーザー(?:であった|だった)", ""),
    # pixivユーザー「X」氏 / pixivユーザー・X氏 / pixivユーザー、X氏 → 「X」氏 / X氏
    (rf"{PR}(?:内|の)?ユーザー(?:である|の)?[・、\s　]?(?=[「『【]|[^、。\s「]{{1,30}}?(?:氏|さん))", ""),
    # pixivユーザーの絵師 → 絵師
    (rf"{PR}(?:内)?ユーザーの(?=絵師|イラストレーター|漫画家|小説家|作家|ゲーム|クリエイター)", ""),
    # pixivに投稿されている / pixivでも連載 → ネット上に投稿されている / ネット上でも連載:
    # the venue stays a venue, it just stops being named.
    (rf"{PR}(?:内|上)?(?:など|等)?に(?=投稿|掲載|連載|公開|発表)", "ネット上に"),
    (rf"{PR}(?:内|上)?(?:など|等)?(?:で|にて)(も)?(?=投稿|掲載|連載|公開|活動|活躍|発表|漫画|イラスト|絵|作品|小説)", r"ネット上で\1"),
    (rf"{PR}(?:内|上)?にも(?=投稿|掲載|連載|公開|発表)", "ネット上にも"),
    # pixiv小説 / pixivタグ / pixivの企画 → 小説 / タグ / 企画
    (rf"{PR}(?:内|上)?(?:の)?(?=(?:公式)?企画|小説|漫画|イラスト|絵師|作品|タグ)", ""),
    # pixivでは / pixiv内では / pixivにおいて(は) / pixivにおける / pixiv上の … → (nothing)
    (rf"{PR}(?:内|上)?(?:等|など)?(?:では|においては|において|における|での|の中では|内の|上の|内で|上で)、?", ""),
    # pixivでオリジナルの…を盛り上げる企画 → オリジナルの…
    (rf"^{PR}(?:内|上)?で(?![はの])", ""),
]
REWRITES = [(re.compile(a, re.IGNORECASE), b) for a, b in REWRITES]

# What a sentence must not start with once something was cut from its front.
BROKEN_END = re.compile(r"(?:、|とは|の|が|を|に|で|は)[。]?$")
DANGLING = re.compile(r"^[のがをにへで、・]")  # not も/は/と: もっぱら, はじめ, とても

# pixiv as part of a name (pixivファンタジア, pixivFANBOX, 「Pixiv…」): a
# thing in the world, not a note about the source. Kept.
SITE_NAME = re.compile(
    rf"(?<=×){P}|{P}(?=\s?×)|{P}(?!ユーザ)(?=[A-Za-zＡ-Ｚａ-ｚァ-ヴ0-9]|[^「『【《]*[」』】》])", re.IGNORECASE)

# Bare URLs in article text, and the wiki markup some summaries kept.
URL = re.compile(r"(?:https?://|www\.)[!-~]+")
WIKI_LINK = re.compile(r"\[\[([^\]>]*)(?:>[^\]]*)?\]\]")  # [[label>target]] -> label
EMPTY_BRACKETS = re.compile(r"[（(]\s*[)）]")
SENTENCE = re.compile(r"[^。！？!?\n]*[。！？!?]?")

INDEX_DROP = ("url", "attribution", "isUpdatable", "indexUrl", "downloadUrl")

STATS = {}


def count(what):
    STATS[what] = STATS.get(what, 0) + 1


def text_of(node) -> str:
    """Flatten structured content to plain text; <li>/<div> become lines."""
    if node is None:
        return ""
    if isinstance(node, str):
        return node
    if isinstance(node, list):
        return "".join(text_of(n) for n in node)
    if isinstance(node, dict):
        if node.get("tag") == "img":
            return ""
        if node.get("tag") == "br":
            return "\n"
        inner = text_of(node.get("content"))
        if node.get("tag") in ("li", "div", "p"):
            return inner.strip() + "\n"
        return inner
    return ""


def clean_sentence(s: str) -> str:
    """One sentence with pixiv taken out of it, or "" when it was only about pixiv."""
    if ADMIN.search(s):
        count("sentence dropped: wiki housekeeping")
        return ""
    if not SITE.search(s):
        return s
    lead = s[: len(s) - len(s.lstrip())]
    out = s
    for rx, repl in REWRITES:
        out = rx.sub(repl, out)
    body = out.strip()
    leftover = [m for m in SITE.finditer(body) if not SITE_NAME.match(body, m.start())]
    broken = out != s and BROKEN_END.search(body) and not BROKEN_END.search(s.strip())
    if leftover or not body or broken or DANGLING.match(body) or len(body.rstrip("。")) < 4:
        count("sentence dropped: about pixiv")
        return ""
    count("sentence rewritten" if out != s else "sentence kept: pixiv is a name")
    return lead + body


def clean_text(text: str) -> str:
    text = text.replace("\r", "")
    text = URL.sub("", text)
    text = WIKI_LINK.sub(r"\1", text).replace("**", "")
    text = re.sub(r"[⇒→]?\[\[[^\]]*$", "", text)  # a link the summary was cut off inside
    text = EMPTY_BRACKETS.sub("", text)
    lines = []
    for line in text.split("\n"):
        line = "".join(clean_sentence(s) for s in SENTENCE.findall(line)).strip()
        # A line that was only "ダウンロード: <url>" or "活動→ <url>" leaves a bare label.
        if line and not re.fullmatch(r".{0,12}[:：→⇒]", line):
            lines.append(line)
    return "\n".join(lines)


def role(node):
    return isinstance(node, dict) and (node.get("data") or {}).get("pixiv")


def clean_pixiv_node(node, in_summary=False):
    """Same tree minus navigation, links unwrapped in place, text cleaned.
    Returns None for a node that has nothing left."""
    if isinstance(node, str):
        out = clean_text(node) if in_summary else URL.sub("", node.replace("\r", ""))
        return out or None
    if isinstance(node, list):
        out = [c for c in (clean_pixiv_node(n, in_summary) for n in node) if c is not None]
        return out or None
    if not isinstance(node, dict):
        return node
    r = role(node)
    if r in PIXIV_NAV:
        return None
    if node.get("tag") == "img" and node.get("path", "").startswith("assets/"):
        return None  # the pixiv logo
    if r == "series" and SITE_SERIES.search(text_of(node)):
        count("series header dropped: «pixiv…»")
        return None  # «pixivユーザー»: says where the article lives, not what it is
    if r == "parent-link" and SITE.search(text_of(node)):
        return None  # "←pixivユーザー": a category of the site, not of the word
    if node.get("tag") == "a":
        # The link goes, its text stays where it was: "←衣服" is still on its bold line.
        return clean_pixiv_node(node.get("content"), in_summary)
    if "content" not in node:
        return node
    content = clean_pixiv_node(node["content"], in_summary or r == "summary")
    if content is None:
        return None
    return {**node, "content": content}


def with_role(node, wanted):
    """Every node carrying data.pixiv == wanted."""
    if isinstance(node, list):
        return [m for n in node for m in with_role(n, wanted)]
    if isinstance(node, dict):
        return [node] if role(node) == wanted else with_role(node.get("content"), wanted)
    return []


def clean_pixiv_glossary(glossary):
    out = []
    for g in glossary:
        if not (isinstance(g, dict) and g.get("type") == "structured-content"):
            g = clean_text(g) if isinstance(g, str) else g
            if g:
                out.append(g)
            continue
        content = clean_pixiv_node(g.get("content"))
        if not with_role(content, "summary"):
            count("entry dropped: nothing left to read")
            return []
        out.append({**g, "content": content})
    return out


def clean_node(node, strip_images: bool):
    """Generic cleaner: unwrap links, optionally drop images."""
    if isinstance(node, list):
        out = [clean_node(n, strip_images) for n in node]
        return [n for n in out if n not in (None, "")]
    if isinstance(node, dict):
        tag = node.get("tag")
        if tag == "a":
            return text_of(node.get("content"))
        if tag == "img":
            if not strip_images:
                return node
            # An inline 外字 glyph is a character in the sentence; keep its place.
            return "〓" if node.get("path", "").startswith("gaiji/") else None
        node = dict(node)
        if "content" in node:
            node["content"] = clean_node(node["content"], strip_images)
        return node
    return node


def clean_generic_glossary(glossary, strip_images: bool):
    out = []
    for g in glossary:
        if isinstance(g, dict) and g.get("type") == "structured-content":
            content = clean_node(g.get("content"), strip_images)
            if strip_images:
                # Image captions such as "筆順：" / "図版：" mean nothing without the image.
                content = clean_node(content, strip_images)
                flat = text_of(content)
                flat = re.sub(r"(?:筆順|図版)：\n*", "", flat)
                flat = re.sub(r"\n{3,}", "\n\n", flat).strip()
                if flat:
                    out.append(flat)
                continue
            out.append({**g, "content": content})
        else:
            out.append(g)
    return out


def is_pixiv(index: dict) -> bool:
    blob = json.dumps(index, ensure_ascii=False).lower()
    return "pixiv" in blob


def clean_index(index: dict, pixiv: bool) -> dict:
    index = {k: v for k, v in index.items() if k not in INDEX_DROP}
    title = index.get("title", "dictionary")
    if pixiv:
        title = re.sub(r"\s*\[[^\]]*\]", "", title)  # "Pixiv Light [2025-12-11]"
        title = title.replace("Pixiv", "Encyclopedia").strip()
        index.pop("description", None)
        index.pop("author", None)
    index["title"] = f"{title} (clean)"
    return index


def clean_zip(src: Path, strip_images: bool) -> Path:
    dst = src.with_name(f"{src.stem} (clean).zip")
    stats = {"entries": 0, "dropped": 0}
    with zipfile.ZipFile(src) as zin:
        index = json.loads(zin.read("index.json"))
        pixiv = is_pixiv(index)
        with zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zout:
            zout.writestr(
                "index.json",
                json.dumps(clean_index(index, pixiv), ensure_ascii=False, indent=2),
            )
            for name in zin.namelist():
                if name == "index.json" or name.endswith("/"):
                    continue
                if name.startswith("term_bank_"):
                    entries = []
                    for e in json.loads(zin.read(name)):
                        stats["entries"] += 1
                        e[5] = (clean_pixiv_glossary(e[5]) if pixiv
                                else clean_generic_glossary(e[5], strip_images))
                        if e[5]:
                            entries.append(e)
                        else:
                            stats["dropped"] += 1
                    zout.writestr(name, json.dumps(entries, ensure_ascii=False))
                elif pixiv and name.startswith("assets/"):
                    continue  # the pixiv logo
                elif strip_images and name.lower().endswith((".png", ".jpg", ".jpeg", ".gif", ".svg")):
                    continue
                else:
                    zout.writestr(name, zin.read(name))  # tag/meta banks, kept images
    kind = "pixiv" if pixiv else "generic"
    for what, n in sorted(STATS.items()):
        print(f"    {what}: {n}")
    STATS.clear()
    print(f"{src.name} [{kind}]: {stats['entries'] - stats['dropped']} kept, "
          f"{stats['dropped']} dropped -> {dst.name}")
    return dst


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("zips", nargs="*", type=Path)
    ap.add_argument("--strip-images", action="store_true",
                    help="drop images and turn entries into plain text")
    args = ap.parse_args()
    zips = args.zips or sorted(Path(__file__).resolve().parent.glob("*.zip"))
    zips = [z for z in zips if not z.stem.endswith("(clean)")]
    if not zips:
        sys.exit("no dictionary zips given or found")
    for z in zips:
        clean_zip(z, args.strip_images)


if __name__ == "__main__":
    main()
