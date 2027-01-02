package xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute;

import java.util.Map;

// Column Compute 노드의 수식 계산기(SPEC-20270102-column-compute D-4~D-10). 아직 구현이 없는 틀입니다.
final class ComputeFormula {

    static final int MAX_LENGTH = 1024;
    static final int MAX_DEPTH = 64;

    static final Map<String, Integer> FUNCTIONS = Map.of();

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

    private ComputeFormula() {
    }

    static ComputeFormula parse(String text, String[] columns) throws FormulaException {
        return new ComputeFormula();
    }

    boolean uses(int column) {
        return false;
    }

    double evaluate(String[] cells) {
        return Double.NaN;
    }
}
