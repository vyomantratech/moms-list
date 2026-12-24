package com.vyomantra.momslist;

import java.util.Locale;
import java.util.regex.*;

/** Parse only explicit quantities. Preserve names such as "7 Up" and "5 Star". */
final class ShoppingText {
    static final Pattern PREFIX=Pattern.compile("^([0-9]+(?:[.,][0-9]+)?)\\s*(kg|g|ml|l|pcs|pack|dozen)\\s+(.+)$",Pattern.CASE_INSENSITIVE);
    static String[] split(String value){
        Matcher m=PREFIX.matcher(value.trim());
        if(!m.matches())return new String[]{value.trim(),"",""};
        String unit=m.group(2).toLowerCase(Locale.ROOT);
        return new String[]{m.group(3).trim(),m.group(1).replace(',','.'),unit.equals("l")?"L":unit};
    }
}
