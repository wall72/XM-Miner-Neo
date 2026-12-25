package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;

// XMBMNodeAssociationRule의 REST 프록시(SPEC-20261225-rest-mnode-rules REQ-1, REQ-12).
public final class RemoteMNodeAssociationRule extends RemoteRuleNode {

    public RemoteMNodeAssociationRule() {
        super(ApiPaths.ASSOCIATIONRULES, "_asso_par");
    }
}
