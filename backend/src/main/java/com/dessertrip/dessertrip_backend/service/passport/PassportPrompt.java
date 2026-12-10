package com.dessertrip.dessertrip_backend.service.passport;

import java.util.List;

/**
 * 디저트 여권 이미지 프롬프트 (확정본, 프로젝트 문서 claude/디저트_여권_AI_프롬프트.md 와 같다). (담당: 배시온)
 * 2026-12-10 수정: 일러스트 도장이 사진 복사본처럼 나와서, 사진은 스티커 안에만 두고 일러스트는 평평한 잉크 도장으로 못박음.
 * 각도는 숫자로 쓰지 않는다 — 모델이 "+7°" 같은 글자를 그려 버린다.
 */
final class PassportPrompt {

    /** 한 항목에 들어갈 글자 (모두 영문 대문자) */
    record Entry(String cafeName, String date, String dessertName, String number) { }

    private static final String[] LETTERS = {"A", "B", "C", "D"};

    private static final String[] STAMP_STYLE = {
            "rectangle, violet ink.",
            "horizontal oval, cobalt blue ink.",
            "rounded rectangle with a double border, crimson red ink.",
            "horizontal oval with a double border, teal green ink."
    };

    private static final String[] TILT = {
            "sticker turned slightly counter-clockwise; illustration turned clearly clockwise; entry stamp turned slightly clockwise.",
            "sticker turned slightly clockwise; illustration turned slightly counter-clockwise; entry stamp turned clearly counter-clockwise.",
            "sticker turned clearly counter-clockwise; illustration turned slightly clockwise; entry stamp turned clearly clockwise.",
            "sticker turned clearly clockwise; illustration turned slightly counter-clockwise; entry stamp turned slightly counter-clockwise."
    };

    private static final String[] PLACEMENT = {
            "Left page: Dessert A, slightly larger, slightly above the middle. Right page: mostly empty paper with only a faint watermark.",
            "Left page: Dessert A slightly above the middle, shifted toward the outer edge. Right page: Dessert B slightly below the middle, shifted toward the binding.",
            "Left page: Dessert A in the upper area, shifted toward the outer edge; Dessert B in the lower area, shifted toward the binding — they must NOT line up in one vertical column. Right page: Dessert C slightly above the middle, shifted toward the outer edge, with generous empty space around it.",
            "Left page: Dessert A upper area toward the outer edge, Dessert B lower area toward the binding. Right page: Dessert C upper area toward the binding, Dessert D lower area toward the outer edge. No two clusters line up in a vertical column."
    };

    private PassportPrompt() { }

    static String build(List<Entry> entries, int leftPageNo) {
        int n = entries.size();
        StringBuilder mapping = new StringBuilder();
        StringBuilder tilt = new StringBuilder();
        StringBuilder style = new StringBuilder();
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < n; i++) {
            String l = LETTERS[i];
            Entry e = entries.get(i);
            if (i > 0) mapping.append(", ");
            mapping.append("photo ").append(i + 1).append(" = Dessert ").append(l);
            tilt.append("- Dessert ").append(l).append(": ").append(TILT[i]).append('\n');
            style.append("- Dessert ").append(l).append(": ").append(STAMP_STYLE[i]).append('\n');
            text.append("Dessert ").append(l).append(" — entry stamp: \"").append(e.cafeName()).append("\" / \"")
                    .append(e.date()).append("\"; typed: \"").append(e.dessertName()).append(" · No. ")
                    .append(e.number()).append("\"\n");
        }
        String left = String.valueOf(leftPageNo), right = String.valueOf(leftPageNo + 1);

        return """
Create ONE image: an open passport, top-down view, a two-page VISA spread that has been used for dessert trips. Photorealistic passport paper with crisp, colorful ink stamps. Single image.

I am uploading %d dessert photo(s) in order: %s. Keep each dessert with its own text. Never mix or replace desserts.

PASSPORT SPREAD (4:3 landscape)
- A real modern passport opened flat: two thin, clean visa pages with rounded corners, a center binding with a soft fold and a neat line of stitching. Nothing crosses the binding.
- Page background: very light tinted security paper (pale mint-to-peach gradient) covered with fine guilloché wave patterns, thin microprint lines and a faint watermark-like emblem of a cupcake in the middle of each page. Clean, bright, official — not old, not stained, not a notebook.
- A row of tiny laser-perforated holes forming a serial number along the outer edge of each page.
- Tiny printed page numbers "%s" (left page) and "%s" (right page) in the top outer corners.

PLACEMENT (natural, hand-stamped feel)
- %s
- Nothing in the image is perfectly straight or upright: every sticker, illustration and entry stamp is rotated, each by a different amount and direction, as if placed by hand on different days.
- Elements within the same cluster may overlap each other slightly at the corners, like real stamps pressed near a sticker. Different clusters never overlap and never cross the binding.

EACH CLUSTER
  1. VISA STICKER with the photo: a rectangular visa label with a pale patterned security background and thin border, glued flat on the page. The dessert photo is printed INSIDE this rectangle and clipped to its edges — nothing of the photo extends outside the sticker. If a photo has a plain or cut-out background, place the dessert on the sticker's patterned background. Keep the photo faithful (same dessert, plate, light and colors; only gentle grading). This sticker is the ONLY place the photo appears.
  2. ILLUSTRATED DESSERT STAMP beside the sticker, about half the size of the sticker: this is NOT a photo and NOT a second copy or cutout of the photo. It is a hand-carved linocut / rubber-stamp print of the same dessert: simplified silhouette with 1–2 defining details, bold carved outlines, flat areas of 2–3 bright spot inks matched to the dessert, no photographic shading, no gradients, no reflections, no realistic texture. Visible carving marks, small white gaps where the paper shows through, uneven ink grain and slight misregistration, as if pressed by hand onto the paper.
  3. ENTRY STAMP near the illustration, crisp official passport stamp look with fine border details and small decorative stars or dots, ink a little uneven at the edges. Contains exactly two lines: cafe name and date.
  4. One line of small typewriter text near the cluster, following the cluster's slight tilt: dessert name and number, in dark navy ink.

TILT FOR EACH ELEMENT (follow; describe rotation visually, do not write it as text)
%s
ENTRY STAMP SHAPE AND INK (follow exactly)
%s
TEXT (uppercase, exact spelling)
%s
TEXT RULE
The only readable text in the whole image is "%s", "%s", and the text listed above. No titles, headers, country names, "VISA", labels like "Dessert A", angle numbers, or any words from these instructions. Microprint and patterns must not form readable words.

MOOD
Bright, clean, joyful and collectible — a real passport filled over time with colorful dessert stamps. Relaxed, natural composition with breathing room.

AVOID
The same dessert appearing twice as a photo, a photorealistic or 3D-shaded illustration, photo cutouts floating outside the sticker, upright or perfectly straight elements, elements aligned in rows or columns, symmetric layout, old notebook look, stained or yellowed paper, polaroid frames, scrapbook style, grid layout, divider lines, headers or labels, clusters overlapping each other, anything crossing the binding, dull muddy brown-only inks, all stamps the same shape or color, mixing desserts, vector icons, clip-art, cartoon, glossy 3D, oversaturated neon, wax seals, postage perforations, emoji, Korean/Chinese/Japanese characters, misspelled or extra text, altering the photos.
""".formatted(n, mapping, left, right, PLACEMENT[n - 1], tilt, style, text, left, right);
    }
}
