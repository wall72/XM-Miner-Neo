package xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import xmminer.xmclient.xmgraph.XMGraphElement;

// SPEC-20261224-model-node-defects AC-4 (REQ-7)
// 서버 XMBMNodeNeuralNetwork.Run()은 성공이면 0, 예외면 -1을 돌려줍니다. 0이 아니면 노드 Run이 실행 오류여야
// XMMinerFrame.ShowRunError의 "Running error at <노드 이름>." 안내가 나옵니다.
class XMMNodeNeuralNetworkRunStatusTest {

    @Test
    void serverSuccessIsRunSuccess() {
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, XMMNodeNeuralNetwork.runStatus(0));
    }

    @Test
    void serverFailureIsRunError() {
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, XMMNodeNeuralNetwork.runStatus(-1));
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, XMMNodeNeuralNetwork.runStatus(1));
    }
}
