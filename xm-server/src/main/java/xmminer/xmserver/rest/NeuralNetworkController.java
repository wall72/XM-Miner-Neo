package xmminer.xmserver.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;

// 신경망 모델 노드(XMBMNodeNeuralNetwork) 핸들 엔드포인트(SPEC-20261224-rest-mnode-neural REQ-1~REQ-9).
@RestController
public class NeuralNetworkController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.NEURALNETWORKS;

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public NeuralNetworkController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.NeuralNetwork(factory.newNeuralNetwork()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }
}
