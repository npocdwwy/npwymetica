package cc.npwymetica.cosmetic.animation;

/**
 * Tiny expression evaluator for simple Blockbench/Molang-like keyframe strings.
 * Supports: numbers, + - * /, parentheses, math.sin, math.cos, math.abs,
 * query.anim_time (seconds into clip), pi.
 */
public final class Molang {
    private Molang() {}

    public static float eval(String expr, float animTime) {
        if (expr == null) return 0f;
        String s = expr.trim();
        if (s.isEmpty() || s.length() > 256) return 0f;
        try {
            return Float.parseFloat(s);
        } catch (NumberFormatException ignored) {}
        try {
            s = s.replace("query.anim_time", Float.toString(animTime));
            s = s.replace("query.life_time", Float.toString(animTime));
            s = s.replace("Math.sin", "math.sin").replace("Math.cos", "math.cos");
            s = s.replace("Math.abs", "math.abs");
            double result = new Parser(s, animTime).parse();
            if (!Double.isFinite(result)) return 0f;
            return (float) Math.max(-4096.0d, Math.min(4096.0d, result));
        } catch (Exception e) {
            return 0f;
        }
    }

    private static class Parser {
        private final String s;
        private final float animTime;
        private int i;

        Parser(String s, float animTime) {
            this.s = s.toLowerCase();
            this.animTime = animTime;
        }

        double parse() {
            double value = parseAdd();
            skip();
            if (i != s.length()) throw new IllegalArgumentException("Unexpected token at " + i);
            if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite Molang result");
            return value;
        }

        private double parseAdd() {
            double v = parseMul();
            while (true) {
                skip();
                if (peek('+')) { i++; v += parseMul(); }
                else if (peek('-')) { i++; v -= parseMul(); }
                else break;
            }
            return v;
        }

        private double parseMul() {
            double v = parseUnary();
            while (true) {
                skip();
                if (peek('*')) { i++; v *= parseUnary(); }
                else if (peek('/')) { i++; double d = parseUnary(); v = d == 0 ? 0 : v / d; }
                else break;
            }
            return v;
        }

        private double parseUnary() {
            skip();
            if (peek('+')) { i++; return parseUnary(); }
            if (peek('-')) { i++; return -parseUnary(); }
            return parsePrimary();
        }

        private double parsePrimary() {
            skip();
            if (peek('(')) {
                i++;
                double v = parseAdd();
                skip();
                if (!peek(')')) throw new IllegalArgumentException("Missing closing parenthesis");
                i++;
                return v;
            }
            if (i < s.length() && (Character.isLetter(s.charAt(i)))) {
                int start = i;
                while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_' || s.charAt(i) == '.')) i++;
                String name = s.substring(start, i);
                skip();
                if (peek('(')) {
                    i++;
                    double arg = parseAdd();
                    skip();
                    if (!peek(')')) throw new IllegalArgumentException("Missing function closing parenthesis");
                    i++;
                    return switch (name) {
                        case "math.sin", "sin" -> Math.sin(Math.toRadians(arg));
                        case "math.cos", "cos" -> Math.cos(Math.toRadians(arg));
                        case "math.abs", "abs" -> Math.abs(arg);
                        case "math.sqrt", "sqrt" -> Math.sqrt(Math.max(0, arg));
                        case "math.floor", "floor" -> Math.floor(arg);
                        case "math.ceil", "ceil" -> Math.ceil(arg);
                        case "math.round", "round" -> Math.floor(arg + 0.5d);
                        default -> throw new IllegalArgumentException("Unsupported Molang function: " + name);
                    };
                }
                if (name.equals("pi")) return Math.PI;
                if (name.equals("query.anim_time") || name.equals("anim_time")) return animTime;
                throw new IllegalArgumentException("Unknown Molang identifier: " + name);
            }
            int start = i;
            if (peek('.') || (i < s.length() && Character.isDigit(s.charAt(i)))) {
                while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
                return Double.parseDouble(s.substring(start, i));
            }
            throw new IllegalArgumentException("Expected Molang value at " + i);
        }

        private void skip() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        }

        private boolean peek(char c) {
            return i < s.length() && s.charAt(i) == c;
        }
    }
}
