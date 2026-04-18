package com.demyasha.electionvote.util;

import org.bukkit.ChatColor;

import java.util.ArrayList;
import java.util.List;

public final class TextUtil {
    private TextUtil() {
    }

    public static String colorize(String text) {
        if (text == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    public static List<String> colorize(List<String> lines) {
        List<String> colored = new ArrayList<>();
        for (String line : lines) {
            colored.add(colorize(line));
        }
        return colored;
    }
}
