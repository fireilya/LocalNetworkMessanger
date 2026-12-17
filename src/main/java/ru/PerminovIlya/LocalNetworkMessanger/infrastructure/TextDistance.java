package ru.PerminovIlya.LocalNetworkMessanger.infrastructure;

public final class TextDistance {
    private TextDistance() {
    }

    public static int levenshtein(String first, String second) {
        var previous = new int[second.length() + 1];
        var current = new int[second.length() + 1];
        for (var j = 0; j <= second.length(); j++)
            previous[j] = j;
        for (var i = 1; i <= first.length(); i++) {
            current[0] = i;
            for (var j = 1; j <= second.length(); j++) {
                var substitutionCost = first.charAt(i - 1) == second.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(
                        Math.min(current[j - 1] + 1, previous[j] + 1),
                        previous[j - 1] + substitutionCost);
            }
            var swap = previous;
            previous = current;
            current = swap;
        }
        return previous[second.length()];
    }
}