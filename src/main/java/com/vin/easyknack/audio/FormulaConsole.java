package com.vin.easyknack.audio;

import java.util.ArrayDeque;
import java.util.List;

/** Recent host messages, accessed on the EDT. */
public final class FormulaConsole {
    private static final ArrayDeque<String> lines=new ArrayDeque<>();
    private static long revision;
    private FormulaConsole() {}
    static void append(List<String> batch){
        lines.addAll(batch);
        while(lines.size()>256)lines.removeFirst();
        revision++;
    }
    public static long revision(){return revision;}
    public static String text(){return String.join("\n",lines);}
}
