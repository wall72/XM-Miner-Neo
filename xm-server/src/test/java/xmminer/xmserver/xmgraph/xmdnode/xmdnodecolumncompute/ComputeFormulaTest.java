package xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ComputeCodes;

// SPEC-20270102-column-compute AC-1 (REQ-3, REQ-9)
// 수식의 우선순위, 함수, 이름 찾기, 한도, 오류 위치와 계산할 수 없는 값(NaN으로 돌려줌)을 봅니다.
class ComputeFormulaTest {

    private static final String[] COLUMNS = {"age", "my col", "나이", "a+b", "C3", "last"};
    private static final String[] CELLS = {"30", "2", "7", "11", "13", "17"};

    private static double value(String formula) {
        return value(formula, CELLS);
    }

    private static double value(String formula, String... cells) {
        return assertDoesNotThrow(() -> ComputeFormula.parse(formula, COLUMNS), formula).evaluate(cells);
    }

    private static void computes(double expected, String formula) {
        assertEquals(expected, value(formula), formula);
    }

    private static void blank(String formula, String... cells) {
        assertTrue(Double.isNaN(value(formula, cells.length == 0 ? CELLS : cells)), formula);
    }

    private static void rejected(String code, int position, String formula) {
        ComputeFormula.FormulaException e = assertThrows(ComputeFormula.FormulaException.class,
                () -> ComputeFormula.parse(formula, COLUMNS), formula);
        assertEquals(code + "@" + position, e.code + "@" + e.position, formula);
    }

    @Test
    void operatorsFollowPrecedenceAndLeftAssociativity() {
        computes(7, "1+2*3");
        computes(9, "(1+2)*3");
        computes(-4, "1-2-3");
        computes(2, "12/3/2");
        computes(8, "12/3*2");
        computes(1.5, "3 / 2");
        computes(90, "(age*3)");
    }

    @Test
    void unarySignsBindTighterThanOperators() {
        computes(-6, "-2*3");
        computes(-6, "2*-3");
        computes(3, "1--2");
        computes(-1, "1+-+2");
        computes(2, "--2");
        computes(-30, "-age");
        computes(-3, "-(1+2)");
    }

    @Test
    void numbersAreDecimalsWithOptionalExponent() {
        computes(0.5, ".5");
        computes(5, "5.");
        computes(1250, "1.25e3");
        computes(0.02, "2E-2");
        computes(200, "2e+2");
        computes(Double.MAX_VALUE, "1.7976931348623157e308");
        rejected(ComputeCodes.FORMULA_BAD_NUMBER, 2, "1+1e309");
        rejected(ComputeCodes.FORMULA_SYNTAX, 0, ".");
        rejected(ComputeCodes.FORMULA_SYNTAX, 3, "1.2.3");
        rejected(ComputeCodes.FORMULA_SYNTAX, 1, "2e");
        rejected(ComputeCodes.FORMULA_SYNTAX, 1, "0x10");
        rejected(ComputeCodes.FORMULA_SYNTAX, 1, "1,5");
    }

    private static Map<String, Integer> functionMeta() throws IOException {
        Map<String, String> meta = new HashMap<>();
        for (String line : Files.readAllLines(Path.of(System.getProperty("xm.libmeta.dir"), "function.meta"),
                StandardCharsets.UTF_8)) {
            int close = line.indexOf(']');
            if (close > 0) {
                meta.put(line.substring(1, close), line.substring(close + 1).trim());
            }
        }
        Map<String, Integer> arities = new HashMap<>();
        for (String name : meta.get("FUNCTION_LIST").split("\\^")) {
            arities.put(name, Integer.parseInt(meta.get(name)));
        }
        return arities;
    }

    private static String call(String name, int arguments) {
        return name + "(" + String.join(",", java.util.Collections.nCopies(arguments, "0.5")) + ")";
    }

    @Test
    void functionsAndArgumentCountsAreThoseOfFunctionMeta() throws IOException {
        Map<String, Integer> meta = functionMeta();
        assertEquals(20, meta.size());
        assertEquals(meta, ComputeFormula.FUNCTIONS);
        meta.forEach((name, arity) -> {
            assertFalse(Double.isNaN(value(call(name, arity))), name);
            rejected(ComputeCodes.FORMULA_ARGUMENT_COUNT, 2, "1+" + call(name, arity + 1));
            if (arity > 0) {
                rejected(ComputeCodes.FORMULA_ARGUMENT_COUNT, 0, call(name, arity - 1));
            }
        });
    }

    @Test
    void functionsComputeTheJavaMathValues() {
        computes(Math.abs(-2.5), "abs(-2.5)");
        computes(Math.acos(0.3), "acos(0.3)");
        computes(Math.asin(0.3), "asin(0.3)");
        computes(Math.atan(0.3), "atan(0.3)");
        computes(Math.cos(0.3), "cos(0.3)");
        computes(Math.exp(1.5), "exp(1.5)");
        computes(Math.floor(-2.5), "floor(-2.5)");
        computes(Math.IEEEremainder(10, 4), "IEEEremainder(10, 4)");
        computes(Math.log(10), "log(10)");
        computes(4, "max(3, 4)");
        computes(3, "min(3, 4)");
        computes(1024, "pow(2, 10)");
        computes(Math.rint(2.5), "rint(2.5)");
        computes(Math.round(2.5), "round(2.5)");
        computes(Math.round(-2.5), "round(-2.5)");
        computes(Math.sin(0.3), "sin(0.3)");
        computes(Math.sqrt(2), "sqrt(2)");
        computes(Math.tan(0.3), "tan(0.3)");
        computes(Math.toDegrees(1), "toDegrees(1)");
        computes(Math.toRadians(90), "toRadians(90)");
        computes(6, "max(age/5, min([my col], 100))");
    }

    // Math.round는 long 범위에서 잘립니다. 큰 값은 이미 정수이므로 그대로여야 합니다.
    @Test
    void roundKeepsValuesBeyondLong() {
        computes(1e300, "round(1e300)");
        computes(-1e300, "round(-1e300)");
    }

    @Test
    void randomIsDrawnForEachEvaluation() throws Exception {
        ComputeFormula f = ComputeFormula.parse("random()", COLUMNS);
        double first = f.evaluate(CELLS);
        double second = f.evaluate(CELLS);
        assertTrue(first >= 0 && first < 1, "random " + first);
        assertNotEquals(first, second);
    }

    @Test
    void namesAreColumnsFirstThenAliases() {
        computes(30, "age");
        computes(7, "나이");
        computes(2, "[my col]");
        computes(11, "[a+b]");
        computes(30, "[age]");
        computes(30, "C0");
        computes(2, "C1");
        computes(17, "C5");
        // 실제 이름이 C3인 다섯째 컬럼이 넷째 컬럼의 별칭 C3보다 먼저입니다.
        computes(13, "C3");
        rejected(ComputeCodes.FORMULA_UNKNOWN_COLUMN, 0, "C6");
        rejected(ComputeCodes.FORMULA_UNKNOWN_COLUMN, 0, "C01");
        rejected(ComputeCodes.FORMULA_UNKNOWN_COLUMN, 0, "c0");
        rejected(ComputeCodes.FORMULA_UNKNOWN_COLUMN, 0, "C99999999999999999999");
        rejected(ComputeCodes.FORMULA_UNKNOWN_COLUMN, 4, "age+Age");
        rejected(ComputeCodes.FORMULA_UNKNOWN_COLUMN, 2, "1+[nope]");
        rejected(ComputeCodes.FORMULA_UNKNOWN_COLUMN, 0, "[]");
        rejected(ComputeCodes.FORMULA_UNKNOWN_COLUMN, 0, "abs");
    }

    @Test
    void aNameBeforeAParenthesisIsAFunction() throws Exception {
        assertEquals(5, ComputeFormula.parse("abs(-2)+abs", new String[] {"abs"}).evaluate(new String[] {"3"}));
        rejected(ComputeCodes.FORMULA_UNKNOWN_FUNCTION, 2, "1+age(2)");
        rejected(ComputeCodes.FORMULA_UNKNOWN_FUNCTION, 0, "ABS(2)");
        rejected(ComputeCodes.FORMULA_UNKNOWN_FUNCTION, 0, "getClass()");
        rejected(ComputeCodes.FORMULA_SYNTAX, 5, "[age](2)");
    }

    @Test
    void usedColumnsAreKnown() throws Exception {
        ComputeFormula f = ComputeFormula.parse("age + C1", COLUMNS);
        assertTrue(f.uses(0) && f.uses(1));
        assertFalse(f.uses(2) || f.uses(3) || f.uses(4) || f.uses(5));
    }

    @Test
    void malformedFormulasReportWhereTheyBreak() {
        rejected(ComputeCodes.FORMULA_EMPTY, 0, "");
        rejected(ComputeCodes.FORMULA_EMPTY, 0, "   ");
        rejected(ComputeCodes.FORMULA_INCOMPLETE, 2, "1+");
        rejected(ComputeCodes.FORMULA_INCOMPLETE, 4, "(1+2");
        rejected(ComputeCodes.FORMULA_INCOMPLETE, 5, "max(1");
        rejected(ComputeCodes.FORMULA_INCOMPLETE, 2, "1+[age");
        rejected(ComputeCodes.FORMULA_SYNTAX, 3, "1+2)");
        rejected(ComputeCodes.FORMULA_SYNTAX, 2, "1 2");
        rejected(ComputeCodes.FORMULA_SYNTAX, 0, "*2");
        rejected(ComputeCodes.FORMULA_SYNTAX, 1, "()");
        rejected(ComputeCodes.FORMULA_SYNTAX, 6, "max(1,)");
        rejected(ComputeCodes.FORMULA_SYNTAX, 4, "abs(,1)");
        rejected(ComputeCodes.FORMULA_SYNTAX, 1, "2^3");
        rejected(ComputeCodes.FORMULA_SYNTAX, 1, "1;2");
        rejected(ComputeCodes.FORMULA_SYNTAX, 3, "age.class");
        rejected(ComputeCodes.FORMULA_SYNTAX, 0, "\"age\"");
        rejected(ComputeCodes.FORMULA_CONTROL_CHARACTER, 1, "1\n+2");
        rejected(ComputeCodes.FORMULA_CONTROL_CHARACTER, 1, "1\t+2");
        rejected(ComputeCodes.FORMULA_CONTROL_CHARACTER, 2, "[a\r[PREVIOUS_NODE]x]");
    }

    @Test
    void lengthIsLimited() {
        String longest = "1" + " ".repeat(ComputeFormula.MAX_LENGTH - 1);
        assertEquals(1024, longest.length());
        computes(1, longest);
        rejected(ComputeCodes.FORMULA_TOO_LONG, 1024, longest + " ");
        // 항이 가장 많은 수식도 계산됩니다.
        computes(512, "1" + "+1".repeat(511));
    }

    @Test
    void nestingIsLimitedForParenthesesFunctionsAndSigns() {
        assertEquals(64, ComputeFormula.MAX_DEPTH);
        computes(1, "(".repeat(64) + "1" + ")".repeat(64));
        rejected(ComputeCodes.FORMULA_TOO_DEEP, 64, "(".repeat(65) + "1" + ")".repeat(65));
        computes(1, "-".repeat(64) + "1");
        rejected(ComputeCodes.FORMULA_TOO_DEEP, 64, "-".repeat(65) + "1");
        computes(1, "abs(".repeat(64) + "1" + ")".repeat(64));
        rejected(ComputeCodes.FORMULA_TOO_DEEP, 256, "abs(".repeat(65) + "1" + ")".repeat(65));
        computes(1, "-(".repeat(32) + "1" + ")".repeat(32));
        rejected(ComputeCodes.FORMULA_TOO_DEEP, 64, "-(".repeat(32) + "-1" + ")".repeat(32));
        // 나란히 놓인 괄호는 깊이가 늘지 않습니다.
        computes(100, "(1)" + "+(1)".repeat(99));
    }

    @Test
    void emptyOrNonNumericCellsCannotBeComputed() {
        for (String cell : new String[] {"", " ", "abc", "1,000", "12d", "5F", "0x1p3", "NaN", "Infinity", "-", "1e400",
            "2026-11-16"}) {
            blank("age*3", cell, "2", "7", "11", "13", "17");
            blank("max(age, 1)", cell, "2", "7", "11", "13", "17");
            blank("pow(age, 0)", cell, "2", "7", "11", "13", "17");
            blank("round(age)", cell, "2", "7", "11", "13", "17");
        }
        assertEquals(-36, value("age*3", " -12 ", "", "", "", "", ""));
        assertEquals(4.5, value("age*3", "1.5e0", "x", "x", "x", "x", "x"));
    }

    @Test
    void anUndefinedIntermediateValueCannotBeComputed() {
        blank("1/0");
        blank("0/0");
        blank("-1/0");
        blank("1/(1/0)");
        blank("round(0/0)");
        blank("pow(0/0, 0)");
        blank("max(1, 1/0)");
        blank("min(1, 1/0)");
        blank("atan(1/0)");
        blank("log(0)");
        blank("log(-1)");
        blank("sqrt(-1)");
        blank("acos(2)");
        blank("IEEEremainder(1, 0)");
        blank("exp(1000)-exp(1000)");
        blank("1e308*10/10");
    }

    // 계산기는 이 20개 함수 밖의 이름을 부를 길이 없습니다(REQ-9).
    @Test
    void theFunctionSetIsFixed() {
        assertEquals(Set.of("abs", "acos", "asin", "atan", "cos", "exp", "floor", "IEEEremainder", "log", "max", "min",
                "pow", "random", "rint", "round", "sin", "sqrt", "tan", "toDegrees", "toRadians"),
                ComputeFormula.FUNCTIONS.keySet());
    }
}
