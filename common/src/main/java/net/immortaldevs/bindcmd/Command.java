package net.immortaldevs.bindcmd;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.ArrayListDeque;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.lang.Math.*;
import static net.immortaldevs.bindcmd.BindCmd.LOGGER;

public final class Command {
    private final CmdType type;
    private final String command;

    private static final List<String> FUNCTIONS = List.of(
            "sqrt", "cbrt", "min", "max", "floor", "ceil", "round", "abs", "sin", "cos", "tan", "asin",
            "acos", "atan", "atan2", "sinh", "cosh", "tanh", "exp", "ln", "log", "log2", "log10"
    );

    public Command(String command) {
        var raw = command.startsWith("@") ? getLastMessage(command) : command;
        this.type = getType(raw);
        var message = this.type == CmdType.COMMAND ? raw.substring(1) : raw;
        this.command = processMessage(message);
    }

    public CmdType getType() {
        return type;
    }

    public String getCommand() {
        return command;
    }

    private CmdType getType(String command) {
        if (command.isBlank()) {
            return CmdType.NONE;
        } else if (command.startsWith("/") && command.substring(1).isBlank()) {
            return CmdType.NONE;
        } else if (command.startsWith("/")) {
            return CmdType.COMMAND;
        }
        return CmdType.MESSAGE;
    }

    private String getLastMessage(String command) {
        try {
            int offset = Integer.parseInt(command.substring(1));
            var history = getChatHistory();
            if (history.isEmpty() || offset < 0 || offset >= history.size()) {
                LOGGER.debug("Chat history reference '{}' out of range (history size {})", command, history.size());
                return "";
            }
            return history.get(history.size() - 1 - offset);
        } catch (NumberFormatException e) {
            LOGGER.debug("Invalid chat history reference '{}'", command);
            return "";
        }
    }

    private ArrayListDeque<String> getChatHistory() {
        //? if >=26.2 {
        var hud = Minecraft.getInstance().gui.hud;
        //?} else {
        /*var hud = Minecraft.getInstance().gui;*/
        //?}
        var chatHud = hud.getChat();
        return chatHud.getRecentChat();
    }

    private String processMessage(String message) {
        if (!message.contains("$")) return message;

        Pattern pattern = Pattern.compile("\\$\\{(.+?)}|\\$(\\w+)");
        Matcher matcher = pattern.matcher(message);
        StringBuilder result = new StringBuilder();

        while (matcher.find()) {
            String expression = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            if (expression == null) expression = "";
            String evaluated = expression;
            try {
                String afterVarReplace = replaceVariables(evaluated);
                String value = evaluateExpression(afterVarReplace != null ? afterVarReplace : evaluated);
                evaluated = value != null ? value : (afterVarReplace != null ? afterVarReplace : matcher.group());
            } catch (Exception _) {
                LOGGER.warn("Failed to evaluate expression '{}'. Leaving as-is", expression);
                evaluated = matcher.group();
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(evaluated));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    @SuppressWarnings("ConstantConditions")
    private String replaceVariables(String expression) {
        Minecraft client = Minecraft.getInstance();
        if (client == null) return null;
        LocalPlayer player = client.player;
        if (player == null) return null;

        Map<String, String> variables = Map.of(
                "username", player.getName().getString(),
                "maxHealth", String.valueOf(player.getMaxHealth()),
                "health", String.valueOf(player.getHealth()),
                "hunger", String.valueOf(player.getFoodData().getFoodLevel()),
                "x", String.valueOf(player.getBlockX()),
                "y", String.valueOf(player.getBlockY()),
                "z", String.valueOf(player.getBlockZ())
        );

        String result = Pattern.compile("\\w+")
                .matcher(expression)
                .replaceAll(match -> {
                    String value = variables.get(match.group());
                    return value != null ? Matcher.quoteReplacement(value) : match.group();
                });

        return result.equals(expression) ? null : result;
    }

    private String evaluateExpression(String expression) {
        List<String> tokens;
        try {
            tokens = tokenize(expression);
        } catch (IllegalArgumentException e) {
            return null;
        }
        if (tokens.size() < 2) {
            return null;
        }

        List<String> output = new ArrayList<>();
        Deque<String> operators = new ArrayDeque<>();

        Map<String, Integer> precedence = Map.of(
                "+", 2,
                "-", 2,
                "*", 3,
                "/", 3,
                "%", 3,
                "^", 4
        );

        Deque<Integer> argumentsRemaining = new ArrayDeque<>();
        boolean expectOperand = true;
        String previous = "";
        for (String token : tokens) {
            if (FUNCTIONS.contains(previous) && !token.equals("(")) {
                throw new IllegalArgumentException("Expected function arguments: " + expression);
            }
            if (token.equals("(")) {
                if (!expectOperand) throw new IllegalArgumentException("Missing operator: " + expression);
                argumentsRemaining.addLast(FUNCTIONS.contains(previous)
                        ? switch (previous) {
                            case "min", "max", "atan2", "log" -> 2;
                            default -> 1;
                        } : -1);
                operators.addLast(token);
            } else if (token.equals(")")) {
                if (expectOperand || argumentsRemaining.isEmpty()) {
                    throw new IllegalArgumentException("Unexpected ')': " + expression);
                }
                int remaining = argumentsRemaining.removeLast();
                if (remaining != -1 && remaining != 1) {
                    throw new IllegalArgumentException("Wrong argument count: " + expression);
                }
                while (!operators.getLast().equals("(")) {
                    output.add(operators.removeLast());
                }
                operators.removeLast();
                if (remaining != -1) output.add(operators.removeLast());
            } else if (token.equals(",")) {
                if (expectOperand || argumentsRemaining.isEmpty() || argumentsRemaining.getLast() <= 1) {
                    throw new IllegalArgumentException("Unexpected argument separator: " + expression);
                }
                argumentsRemaining.addLast(argumentsRemaining.removeLast() - 1);
                while (!operators.getLast().equals("(")) {
                    output.add(operators.removeLast());
                }
                expectOperand = true;
            } else if (isDouble(token)) {
                if (!expectOperand) throw new IllegalArgumentException("Missing operator: " + expression);
                output.add(token);
                expectOperand = false;
            } else if (FUNCTIONS.contains(token)) {
                if (!expectOperand) throw new IllegalArgumentException("Missing operator: " + expression);
                operators.addLast(token);
            } else if (precedence.containsKey(token)) {
                if (expectOperand) throw new IllegalArgumentException("Missing operand: " + expression);
                int tokenPrec = precedence.get(token);
                while (!operators.isEmpty() && !operators.getLast().equals("(")) {
                    int lastPrec = precedence.get(operators.getLast());
                    boolean leftAssoc = !token.equals("^");
                    if (tokenPrec < lastPrec || (tokenPrec == lastPrec && leftAssoc)) {
                        output.add(operators.removeLast());
                    } else {
                        break;
                    }
                }
                operators.addLast(token);
                expectOperand = true;
            }
            previous = token;
        }
        if (expectOperand) throw new IllegalArgumentException("Missing operand: " + expression);

        while (!operators.isEmpty()) {
            if (operators.getLast().equals("(")) {
                throw new IllegalArgumentException("Unmatched '(': " + expression);
            }
            output.add(operators.removeLast());
        }

        Deque<Double> stack = new ArrayDeque<>();
        for (String token : output) {
            if (isDouble(token)) {
                stack.addLast(Double.parseDouble(token));
            } else if (FUNCTIONS.contains(token)) {
                double operand = stack.removeLast();
                double result;
                switch (token) {
                    case "min" -> result = min(operand, stack.removeLast());
                    case "max" -> result = max(operand, stack.removeLast());
                    case "floor" -> result = floor(operand);
                    case "ceil" -> result = ceil(operand);
                    case "round" -> result = round(operand);
                    case "sqrt" -> result = sqrt(operand);
                    case "cbrt" -> result = cbrt(operand);
                    case "abs" -> result = abs(operand);
                    case "sin" -> result = sin(operand);
                    case "cos" -> result = cos(operand);
                    case "tan" -> result = tan(operand);
                    case "asin" -> result = asin(operand);
                    case "acos" -> result = acos(operand);
                    case "atan" -> result = atan(operand);
                    case "atan2" -> result = atan2(stack.removeLast(), operand);
                    case "sinh" -> result = sinh(operand);
                    case "cosh" -> result = cosh(operand);
                    case "tanh" -> result = tanh(operand);
                    case "exp" -> result = exp(operand);
                    case "ln" -> result = log(operand);
                    case "log" -> {
                        double base = stack.removeLast();
                        result = log(operand) / log(base);
                    }
                    case "log2" -> result = log(operand) / log(2.0);
                    case "log10" -> result = log10(operand);
                    default -> throw new IllegalArgumentException("Unknown operator: " + token);
                }
                stack.addLast(result);
            } else if (precedence.containsKey(token)) {
                double operand2 = stack.removeLast();
                double operand1 = stack.removeLast();
                double result = getResult(token, operand1, operand2);
                stack.addLast(result);
            }
        }

        if (stack.size() != 1) {
            throw new IllegalArgumentException("Malformed expression: " + expression);
        }
        double result = stack.removeLast();
        if (Double.isNaN(result)) throw new ArithmeticException("Result is NaN");
        if (Double.isInfinite(result)) return "∞";
        if (result % 1.0 == 0.0 && Math.abs(result) <= Long.MAX_VALUE) {
            return Long.toString((long) result);
        }
        return Double.toString(result);
    }

    private List<String> tokenize(String expression) {
        List<String> tokens = new ArrayList<>();
        int i = 0;
        int n = expression.length();
        while (i < n) {
            char c = expression.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
            } else if (c == '-' && !isOperand(tokens)) {
                int end = scanNumber(expression, i);
                tokens.add(end > i ? expression.substring(i, end) : "-");
                i = Math.max(end, i + 1);
            } else if (c == '.' || Character.isDigit(c)) {
                int end = scanNumber(expression, i);
                if (end == i) throw new IllegalArgumentException("Unexpected character: " + c);
                tokens.add(expression.substring(i, end));
                i = end;
            } else if (Character.isLetter(c)) {
                int end = i + 1;
                while (end < n && (Character.isLetterOrDigit(expression.charAt(end)) || expression.charAt(end) == '_')) {
                    end++;
                }
                String word = expression.substring(i, end);
                if (!FUNCTIONS.contains(word)) {
                    throw new IllegalArgumentException("Unknown identifier: " + word);
                }
                tokens.add(word);
                i = end;
            } else if ("()+-*/%^,".indexOf(c) >= 0) {
                tokens.add(String.valueOf(c));
                i++;
            } else {
                throw new IllegalArgumentException("Unexpected character: " + c);
            }
        }
        return tokens;
    }

    private static int scanNumber(String expression, int start) {
        int i = start;
        int n = expression.length();
        if (i < n && expression.charAt(i) == '-') i++;
        boolean hasMantissa = false;
        while (i < n && Character.isDigit(expression.charAt(i))) {
            i++;
            hasMantissa = true;
        }
        if (i < n && expression.charAt(i) == '.' && i + 1 < n && Character.isDigit(expression.charAt(i + 1))) {
            i++;
            while (i < n && Character.isDigit(expression.charAt(i))) i++;
            hasMantissa = true;
        }
        if (!hasMantissa) return start;
        if (i < n && (expression.charAt(i) == 'e' || expression.charAt(i) == 'E')) {
            int exponentEnd = i + 1;
            if (exponentEnd < n && (expression.charAt(exponentEnd) == '+' || expression.charAt(exponentEnd) == '-')) {
                exponentEnd++;
            }
            if (exponentEnd < n && Character.isDigit(expression.charAt(exponentEnd))) {
                while (exponentEnd < n && Character.isDigit(expression.charAt(exponentEnd))) exponentEnd++;
                i = exponentEnd;
            }
        }
        return i;
    }

    private boolean isOperand(List<String> tokens) {
        if (tokens.isEmpty()) return false;
        String last = tokens.getLast();
        return last.equals(")") || isDouble(last);
    }

    private static double getResult(String token, double operand1, double operand2) {
        return switch (token) {
            case "+" -> operand1 + operand2;
            case "-" -> operand1 - operand2;
            case "*" -> operand1 * operand2;
            case "/" -> operand1 / operand2;
            case "%" -> operand1 % operand2;
            case "^" -> pow(operand1, operand2);
            default -> throw new IllegalArgumentException("Unknown operator: " + token);
        };
    }

    private boolean isDouble(String value) {
        try {
            Double.parseDouble(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public enum CmdType {
        MESSAGE,
        COMMAND,
        NONE
    }
}
