package xmminer.xmserver.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;

// 연관 규칙 모델 노드(XMBMNodeAssociationRule) 핸들 엔드포인트(SPEC-20261225-rest-mnode-rules).
@RestController
@RequestMapping(ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.ASSOCIATIONRULES)
public class AssociationRuleController extends RuleController<LegacyHandles.Association> {

    public AssociationRuleController(HandleCalls calls, LegacyFactory factory) {
        super(calls, factory, LegacyHandles.Association.class, RulePolicy.Kind.ASSOCIATION);
    }

    @Override
    LegacyHandles.Association newHandle() {
        return new LegacyHandles.Association(factory.newAssociationRule());
    }
}
