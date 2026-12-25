package xmminer.xmserver.rest;

import java.util.function.Consumer;
import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.BooleanValue;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NextArcStatusRequest;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;

// 열 선택 노드(XMBDNodeColumnSelect) 핸들 엔드포인트(SPEC-20261224-rest-dnode-query REQ-1~REQ-6).
// 모든 호출은 exclusive입니다. 이름과 값은 레거시를 부르기 전에 검사합니다.
@RestController
public class ColumnSelectController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.COLUMNSELECTS;
    static final String HANDLE = HANDLES + "/{h}";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public ColumnSelectController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    private <R> R exclusive(String sid, String h, Function<XMBDNodeColumnSelect, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.ColumnSelect.class, x -> f.apply(x.legacy));
    }

    private ResponseEntity<Void> apply(String sid, String h, Consumer<XMBDNodeColumnSelect> call) {
        exclusive(sid, h, legacy -> {
            call.accept(legacy);
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    private StringArrayValue strings(String sid, String h, Function<XMBDNodeColumnSelect, String[]> f) {
        return new StringArrayValue(exclusive(sid, h, f));
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.ColumnSelect(factory.newColumnSelect()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FILE_STATUS)
    public IntValue fileStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NextArcStatusRequest req) {
        DNodePolicy.checkNames(req.projectName(), req.previousArc(), req.nextArc());
        return new IntValue(exclusive(sid, h,
                legacy -> legacy.setFileStatus(req.projectName(), req.previousArc(), req.nextArc())));
    }

    // Run이 부르는 색인 갱신(SPEC-20261225-file-node-row-count REQ-6~REQ-8). 0 성공, 1 실패입니다.
    @PostMapping(HANDLE + "/" + ApiPaths.REFRESH_ROW_INDEX)
    public IntValue refreshRowIndex(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NextArcStatusRequest req) {
        DNodePolicy.checkNames(req.projectName(), req.previousArc(), req.nextArc());
        return new IntValue(exclusive(sid, h,
                legacy -> legacy.refreshRowIndex(req.projectName(), req.previousArc(), req.nextArc())));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CLOSE)
    public ResponseEntity<Void> close(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return apply(sid, h, XMBDNodeColumnSelect::close);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_LIST)
    public StringArrayValue columnList(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeColumnSelect::getColumnList);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_TYPE)
    public StringArrayValue columnType(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeColumnSelect::getColumnType);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.AVERAGE_VALUE)
    public StringArrayValue averageValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeColumnSelect::getAverageValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.MAX_VALUE)
    public StringArrayValue maxValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeColumnSelect::getMaxValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.MIN_VALUE)
    public StringArrayValue minValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeColumnSelect::getMinValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.MAX_FREQ_VALUE)
    public StringArrayValue maxFreqValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeColumnSelect::getMaxFreqValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.MISS_PERCENT)
    public StringArrayValue missPercent(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeColumnSelect::getMissPercent);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.NEW_COLUMN_LIST)
    public ResponseEntity<Void> newColumnList(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody StringArrayValue req) {
        DNodePolicy.checkColumnNames(req.value());
        return apply(sid, h, legacy -> legacy.setNewColumnList(req.value()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CAL_DIALOG_OPEN)
    public BooleanValue calDialogOpen(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new BooleanValue(exclusive(sid, h, XMBDNodeColumnSelect::getCalDialogOpen));
    }
}
