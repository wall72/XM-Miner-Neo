package xmminer.xmclient.xmgraph;

import javax.swing.JFrame;

// 창 없이 실행 흐름을 시험하는 그래프 도우미입니다(SPEC-20261226-visible-defects).
public final class GraphFixtures {

    /** Run이 정해진 값을 돌려주고 호출 횟수를 적는 노드입니다. */
    public static final class FakeNode extends XMNode {
        public int result;
        public int runs;

        public FakeNode(String name, int result) {
            super(XMGraphElement.XMGESTAT_VNODE_NORMAL);
            SetName(name);
            this.result = result;
            SetStatRun(XMGraphElement.XMGESTAT_RUN_NORUN);
            SetStatEdit(XMGraphElement.XMGESTAT_EDIT_NOCHANGE);
        }

        @Override
        public int Run(JFrame frame, XMGraph graph) {
            runs++;
            return result;
        }
    }

    public static XMGraph graph(XMNode... nodes) {
        XMGraph graph = new XMGraph();
        for (XMNode node : nodes) {
            graph.AddNode(node);
        }
        return graph;
    }

    public static void connect(XMGraph graph, XMNode from, XMNode to) {
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        arc.m_fromNode = from;
        arc.m_toNode = to;
        graph.AddArc(arc);
    }

    public static void select(XMNode node) {
        node.m_bSelected = true;
    }

    private GraphFixtures() {
    }
}
