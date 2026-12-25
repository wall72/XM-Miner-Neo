package xmminer.xmserver.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;

// 순차 규칙 모델 노드(XMBMNodeSequenceRule) 핸들 엔드포인트(SPEC-20261225-rest-mnode-rules).
@RestController
@RequestMapping(ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.SEQUENCERULES)
public class SequenceRuleController extends RuleController<LegacyHandles.Sequence> {

    public SequenceRuleController(HandleCalls calls, LegacyFactory factory) {
        super(calls, factory, LegacyHandles.Sequence.class, RulePolicy.Kind.SEQUENCE);
    }

    @Override
    LegacyHandles.Sequence newHandle() {
        return new LegacyHandles.Sequence(factory.newSequenceRule());
    }
}
