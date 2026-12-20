package com.rsedit;

import android.graphics.Color;
import android.text.Editable;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pewarnaan sintaks Rust sederhana (berbasis regex, tanpa library tambahan). */
final class Highlighter {
    private static final int C_COMMENT = Color.parseColor("#6A737D");
    private static final int C_STRING = Color.parseColor("#9ECE6A");
    private static final int C_ATTR = Color.parseColor("#BB9AF7");
    private static final int C_KEYWORD = Color.parseColor("#F7768E");
    private static final int C_NUMBER = Color.parseColor("#FF9E64");
    private static final int C_TYPE = Color.parseColor("#7DCFFF");

    // Grup: 1 komentar, 2 string, 3 atribut, 4 keyword, 5 angka, 6 tipe (HurufBesar)
    private static final Pattern P = Pattern.compile(
            "(//[^\\n]*|/\\*[\\s\\S]*?\\*/)"
                    + "|(\"(?:\\\\.|[^\"\\\\])*\")"
                    + "|(#!?\\[[^\\]\\n]*\\])"
                    + "|(\\b(?:as|async|await|break|const|continue|crate|dyn|else|enum|extern|false|fn|for|if|impl|in|let|loop|match|mod|move|mut|pub|ref|return|self|Self|static|struct|super|trait|true|type|unsafe|use|where|while)\\b)"
                    + "|(\\b\\d[\\d_]*(?:\\.\\d+)?(?:f32|f64|u8|u16|u32|u64|usize|i8|i16|i32|i64|isize)?\\b)"
                    + "|(\\b[A-Z][A-Za-z0-9_]*\\b)");

    private static final int MAX_LEN = 80000;

    private Highlighter() {
    }

    static void clear(Editable e) {
        ForegroundColorSpan[] old = e.getSpans(0, e.length(), ForegroundColorSpan.class);
        for (ForegroundColorSpan s : old) e.removeSpan(s);
    }

    static void apply(Editable e) {
        clear(e);
        if (e.length() > MAX_LEN) return;
        Matcher m = P.matcher(e);
        while (m.find()) {
            int color;
            if (m.group(1) != null) color = C_COMMENT;
            else if (m.group(2) != null) color = C_STRING;
            else if (m.group(3) != null) color = C_ATTR;
            else if (m.group(4) != null) color = C_KEYWORD;
            else if (m.group(5) != null) color = C_NUMBER;
            else color = C_TYPE;
            e.setSpan(new ForegroundColorSpan(color), m.start(), m.end(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }
}
