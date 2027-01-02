package xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import xmminer.xmapi.ComputeCodes;

// Column Compute 노드의 수식 계산기(SPEC-20270102-column-compute D-4~D-10, REQ-9).
//   식 = 항 {(+|-) 항}, 항 = 단항 {(*|/) 단항}, 단항 = (+|-) 단항 | 기본값
//   기본값 = 상수 | ( 식 ) | 함수( 식 {, 식} ) | 컬럼 이름 | [컬럼 이름] | 별칭(C0부터)
// 정해진 문법과 함수만 계산하며 스크립트 엔진과 리플렉션을 쓰지 않습니다. 오류는 code와 위치만 담습니다.
// 계산할 수 없는 값(빈 셀, 숫자가 아닌 값, 계산 중간이나 결과의 NaN·무한대)은 NaN으로 나타냅니다.
final class ComputeFormula {

    static final int MAX_LENGTH = 1024;
    // 괄호, 함수 호출, 이어진 단항 부호를 함께 셉니다.
    static final int MAX_DEPTH = 64;

    // 함수 이름과 인수 개수. function.meta와 같아야 합니다(ComputeFormulaTest가 확인).
    static final Map<String, Integer> FUNCTIONS = Map.ofEntries(
            Map.entry("abs", 1), Map.entry("acos", 1), Map.entry("asin", 1), Map.entry("atan", 1),
            Map.entry("cos", 1), Map.entry("exp", 1), Map.entry("floor", 1), Map.entry("IEEEremainder", 2),
            Map.entry("log", 1), Map.entry("max", 2), Map.entry("min", 2), Map.entry("pow", 2),
            Map.entry("random", 0), Map.entry("rint", 1), Map.entry("round", 1), Map.entry("sin", 1),
            Map.entry("sqrt", 1), Map.entry("tan", 1), Map.entry("toDegrees", 1), Map.entry("toRadians", 1));

    private static final Pattern NUMBER = Pattern.compile("([0-9]+(\\.[0-9]*)?|\\.[0-9]+)([eE][+-]?[0-9]+)?");
    private static final Pattern ALIAS = Pattern.compile("C(0|[1-9][0-9]{0,8})");
    // 이 값부터는 double이 모두 정수입니다.
    private static final double ALL_INTEGERS = 1L << 52;

    static final class FormulaException extends Exception {
        private static final long serialVersionUID = 1L;
        final String code;
        final int position;

        FormulaException(String code, int position) {
            super(code);
            this.code = code;
            this.position = position;
        }
    }

    private interface Node {
        double value(double[] cells);
    }

    private final Node root;
    private final boolean[] used;

    private ComputeFormula(Node root, boolean[] used) {
        this.root = root;
        this.used = used;
    }

    static ComputeFormula parse(String text, String[] columns) throws FormulaException {
        if (text == null || text.isBlank()) {
            throw new FormulaException(ComputeCodes.FORMULA_EMPTY, 0);
        }
        if (text.length() > MAX_LENGTH) {
            throw new FormulaException(ComputeCodes.FORMULA_TOO_LONG, MAX_LENGTH);
        }
        // 줄바꿈이 없으므로 메타 파일의 한 줄에 그대로 저장됩니다.
        for (int i = 0; i < text.length(); i++) {
            if (Character.isISOControl(text.charAt(i))) {
                throw new FormulaException(ComputeCodes.FORMULA_CONTROL_CHARACTER, i);
            }
        }
        Parser parser = new Parser(text, columns);
        Node root = parser.expression();
        parser.expectEnd();
        return new ComputeFormula(root, parser.used);
    }

    // 수식이 이 컬럼(0부터)의 값을 읽는지입니다.
    boolean uses(int column) {
        return used[column];
    }

    // 한 행의 값입니다. cells는 컬럼 순서이고, 수식이 쓰지 않는 컬럼은 보지 않습니다.
    double evaluate(String[] cells) {
        double[] numbers = new double[used.length];
        for (int i = 0; i < used.length; i++) {
            if (used[i]) {
                numbers[i] = number(cells[i]);
            }
        }
        return root.value(numbers);
    }

    // 십진수만 숫자로 읽습니다. Double.parseDouble이 받는 NaN, Infinity, 0x1p3, 12d, 5F는 숫자가 아닙니다.
    private static double number(String cell) {
        String s = cell.trim();
        for (int i = 0; i < s.length(); i++) {
            if ("0123456789+-.eE".indexOf(s.charAt(i)) < 0) {
                return Double.NaN;
            }
        }
        try {
            return finite(Double.parseDouble(s));
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? value : Double.NaN;
    }

    private static double call(String function, double a, double b) {
        // pow(NaN, 0)은 1이고 Math.round(NaN)은 0입니다. 계산할 수 없는 인수는 먼저 거릅니다.
        if (Double.isNaN(a) || Double.isNaN(b)) {
            return Double.NaN;
        }
        return finite(switch (function) {
            case "abs" -> Math.abs(a);
            case "acos" -> Math.acos(a);
            case "asin" -> Math.asin(a);
            case "atan" -> Math.atan(a);
            case "cos" -> Math.cos(a);
            case "exp" -> Math.exp(a);
            case "floor" -> Math.floor(a);
            case "IEEEremainder" -> Math.IEEEremainder(a, b);
            case "log" -> Math.log(a);
            case "max" -> Math.max(a, b);
            case "min" -> Math.min(a, b);
            case "pow" -> Math.pow(a, b);
            case "random" -> Math.random();
            case "rint" -> Math.rint(a);
            // Math.round는 long 범위에서 잘립니다.
            case "round" -> Math.abs(a) < ALL_INTEGERS ? Math.round(a) : a;
            case "sin" -> Math.sin(a);
            case "sqrt" -> Math.sqrt(a);
            case "tan" -> Math.tan(a);
            case "toDegrees" -> Math.toDegrees(a);
            case "toRadians" -> Math.toRadians(a);
            default -> throw new IllegalStateException();
        });
    }

    private static final class Parser {
        private final String text;
        private final String[] columns;
        private final boolean[] used;
        private int pos;
        private int depth;

        Parser(String text, String[] columns) {
            this.text = text;
            this.columns = columns;
            this.used = new boolean[columns.length];
        }

        Node expression() throws FormulaException {
            Node left = term();
            while (true) {
                char op = peek();
                if (op != '+' && op != '-') {
                    return left;
                }
                pos++;
                Node l = left;
                Node r = term();
                left = op == '+' ? c -> finite(l.value(c) + r.value(c)) : c -> finite(l.value(c) - r.value(c));
            }
        }

        private Node term() throws FormulaException {
            Node left = unary();
            while (true) {
                char op = peek();
                if (op != '*' && op != '/') {
                    return left;
                }
                pos++;
                Node l = left;
                Node r = unary();
                left = op == '*' ? c -> finite(l.value(c) * r.value(c)) : c -> finite(l.value(c) / r.value(c));
            }
        }

        private Node unary() throws FormulaException {
            char sign = peek();
            if (sign != '+' && sign != '-') {
                return primary();
            }
            enter(pos);
            pos++;
            Node operand = unary();
            depth--;
            return sign == '+' ? operand : c -> -operand.value(c);
        }

        private Node primary() throws FormulaException {
            char c = peek();
            int start = pos;
            if (start == text.length()) {
                throw new FormulaException(ComputeCodes.FORMULA_INCOMPLETE, start);
            }
            if (c == '(') {
                enter(start);
                pos++;
                Node inner = expression();
                close();
                return inner;
            }
            if (c == '[') {
                int end = text.indexOf(']', start);
                if (end < 0) {
                    throw new FormulaException(ComputeCodes.FORMULA_INCOMPLETE, start);
                }
                pos = end + 1;
                return column(text.substring(start + 1, end), start);
            }
            Matcher number = NUMBER.matcher(text).region(start, text.length());
            if (number.lookingAt()) {
                double value = Double.parseDouble(number.group());
                if (!Double.isFinite(value)) {
                    throw new FormulaException(ComputeCodes.FORMULA_BAD_NUMBER, start);
                }
                pos = number.end();
                return cells -> value;
            }
            String name = name();
            if (peek() == '(') {
                return function(name, start);
            }
            return column(name, start);
        }

        // 글자·숫자·_로만 되고 숫자로 시작하지 않는 이름입니다.
        private String name() throws FormulaException {
            int start = pos;
            while (pos < text.length()) {
                int c = text.codePointAt(pos);
                if (c != '_' && !Character.isLetter(c) && (pos == start || !Character.isDigit(c))) {
                    break;
                }
                pos += Character.charCount(c);
            }
            if (pos == start) {
                throw new FormulaException(ComputeCodes.FORMULA_SYNTAX, start);
            }
            return text.substring(start, pos);
        }

        private Node function(String name, int start) throws FormulaException {
            Integer arity = FUNCTIONS.get(name);
            if (arity == null) {
                throw new FormulaException(ComputeCodes.FORMULA_UNKNOWN_FUNCTION, start);
            }
            enter(start);
            pos++;
            List<Node> arguments = new ArrayList<>();
            if (peek() != ')') {
                arguments.add(expression());
                while (peek() == ',') {
                    pos++;
                    arguments.add(expression());
                }
            }
            close();
            if (arguments.size() != arity) {
                throw new FormulaException(ComputeCodes.FORMULA_ARGUMENT_COUNT, start);
            }
            Node a = arity > 0 ? arguments.get(0) : c -> 0;
            Node b = arity > 1 ? arguments.get(1) : c -> 0;
            return c -> call(name, a.value(c), b.value(c));
        }

        // 실제 이름이 먼저이고 그다음이 별칭입니다.
        private Node column(String name, int start) throws FormulaException {
            int index = List.of(columns).indexOf(name);
            if (index < 0) {
                Matcher alias = ALIAS.matcher(name);
                index = alias.matches() ? Integer.parseInt(alias.group(1)) : columns.length;
            }
            if (index >= columns.length) {
                throw new FormulaException(ComputeCodes.FORMULA_UNKNOWN_COLUMN, start);
            }
            used[index] = true;
            int column = index;
            return c -> c[column];
        }

        private void enter(int start) throws FormulaException {
            if (++depth > MAX_DEPTH) {
                throw new FormulaException(ComputeCodes.FORMULA_TOO_DEEP, start);
            }
        }

        private void close() throws FormulaException {
            if (peek() != ')') {
                throw unexpected();
            }
            pos++;
            depth--;
        }

        void expectEnd() throws FormulaException {
            peek();
            if (pos < text.length()) {
                throw unexpected();
            }
        }

        private FormulaException unexpected() {
            return new FormulaException(
                    pos == text.length() ? ComputeCodes.FORMULA_INCOMPLETE : ComputeCodes.FORMULA_SYNTAX, pos);
        }

        // 공백을 건너뛴 다음 글자이고, 끝이면 0입니다(제어 문자는 parse가 이미 거절했습니다).
        private char peek() {
            while (pos < text.length() && text.charAt(pos) == ' ') {
                pos++;
            }
            return pos < text.length() ? text.charAt(pos) : 0;
        }
    }
}
