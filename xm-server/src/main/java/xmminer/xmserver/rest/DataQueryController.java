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
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.NextArcStatusRequest;
import xmminer.xmapi.QueryArrayRequest;
import xmminer.xmapi.ReadStatusRequest;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;

// 질의 노드(XMBDNodeDataQuery) 핸들 엔드포인트(SPEC-20261224-rest-dnode-query REQ-1~REQ-8).
// 조회·조건·저장·close는 exclusive입니다. 이름과 값은 레거시를 부르기 전에 검사합니다.
@RestController
public class DataQueryController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.DATAQUERIES;
    static final String HANDLE = HANDLES + "/{h}";

    // 조회 상태(처음·이전·다음·끝), 조회 방식(전체·조건·조건 밖), 변환(삭제·저장)의 마지막 번호입니다.
    private static final int LAST_READ_STATUS = 3;
    private static final int FIRST_QUERY_OPTION = 1;
    private static final int LAST_QUERY_OPTION = 3;
    private static final int LAST_TRANS_STATUS = 1;

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public DataQueryController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    private <R> R exclusive(String sid, String h, Function<LegacyHandles.DataQuery, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.DataQuery.class, f);
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.DataQuery, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.DataQuery.class, f);
    }

    private ResponseEntity<Void> apply(String sid, String h, Consumer<XMBDNodeDataQuery> call) {
        exclusive(sid, h, x -> {
            call.accept(x.legacy);
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    private StringArrayValue strings(String sid, String h, Function<XMBDNodeDataQuery, String[]> f) {
        return new StringArrayValue(exclusive(sid, h, x -> f.apply(x.legacy)));
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.DataQuery(factory.newDataQuery()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FILE_STATUS)
    public IntValue fileStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NextArcStatusRequest req) {
        DNodePolicy.checkNames(req.projectName(), req.previousArc(), req.nextArc());
        return new IntValue(exclusive(sid, h, x -> {
            x.columns = -1;
            int result = x.legacy.setFileStatus(req.projectName(), req.previousArc(), req.nextArc());
            if (result == 0) {
                x.columns = x.legacy.getColumnList().length;
            }
            return result;
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CLOSE)
    public ResponseEntity<Void> close(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return apply(sid, h, XMBDNodeDataQuery::close);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SAVE_META_DATA)
    public ResponseEntity<Void> saveMetaData(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return apply(sid, h, XMBDNodeDataQuery::saveMetaData);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SAVE_RUN_META_DATA)
    public ResponseEntity<Void> saveRunMetaData(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return apply(sid, h, XMBDNodeDataQuery::saveRunMetaData);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.READ_STATUS)
    public ResponseEntity<Void> readStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ReadStatusRequest req) {
        DNodePolicy.checkChoice(req.status(), LAST_READ_STATUS);
        DNodePolicy.require(req.queryOption() >= FIRST_QUERY_OPTION && req.queryOption() <= LAST_QUERY_OPTION);
        return apply(sid, h, legacy -> legacy.setReadStatus(req.status(), req.queryOption()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.DATA)
    public StringTableValue data(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringTableValue(exclusive(sid, h, x -> x.legacy.getData()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FILTER_VALUE_QUERY_INIT)
    public IntValue filterValueQueryInit(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        DNodePolicy.checkColumnName(req.name());
        return new IntValue(exclusive(sid, h, x -> x.legacy.setFilterValueQueryInitStatus(req.name())));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FILTER_VALUE_READ_STATUS)
    public ResponseEntity<Void> filterValueReadStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody IntValue req) {
        DNodePolicy.checkChoice(req.value(), LAST_READ_STATUS);
        return apply(sid, h, legacy -> legacy.setFilterValueReadStatus(req.value()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SET_FILTER_VALUE)
    public ResponseEntity<Void> setFilterValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return apply(sid, h, XMBDNodeDataQuery::setFilterValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FILTER_VALUE_QUERY_CLOSE)
    public ResponseEntity<Void> filterValueQueryClose(@PathVariable("sid") String sid,
            @PathVariable("h") String h) {
        return apply(sid, h, XMBDNodeDataQuery::filterValueQueryStatusClose);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FILTER_VALUE)
    public StringArrayValue filterValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeDataQuery::getFilterValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FREQUENCY_VALUE)
    public StringArrayValue frequencyValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeDataQuery::getFrequencyValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PERCENT_VALUE)
    public StringArrayValue percentValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeDataQuery::getPercentValue);
    }

    // 열 수는 지난 setFileStatus의 값이므로 잠금 안에서 검사합니다(REQ-6).
    @PostMapping(HANDLE + "/" + ApiPaths.QUERY_ARRAY)
    public ResponseEntity<Void> queryArray(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody QueryArrayRequest req) {
        exclusive(sid, h, x -> {
            DNodePolicy.checkQuery(req.parse(), req.index(), req.opt(), req.ser(), x.columns);
            x.legacy.setQueryArray(req.parse(), req.index(), req.opt(), req.ser());
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.NEW_ROW_SET)
    public ResponseEntity<Void> newRowSet(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody BooleanValue req) {
        return apply(sid, h, legacy -> legacy.newRowSet(req.value()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.TRANS_STATUS)
    public ResponseEntity<Void> transStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody IntValue req) {
        DNodePolicy.checkChoice(req.value(), LAST_TRANS_STATUS);
        return apply(sid, h, legacy -> legacy.setTransStatus(req.value()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_LIST)
    public StringArrayValue columnList(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeDataQuery::getColumnList);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_TYPE)
    public StringArrayValue columnType(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeDataQuery::getColumnType);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.AVERAGE_VALUE)
    public StringArrayValue averageValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeDataQuery::getAverageValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.MAX_VALUE)
    public StringArrayValue maxValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeDataQuery::getMaxValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.MIN_VALUE)
    public StringArrayValue minValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeDataQuery::getMinValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.MAX_FREQ_VALUE)
    public StringArrayValue maxFreqValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeDataQuery::getMaxFreqValue);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.MISS_PERCENT)
    public StringArrayValue missPercent(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return strings(sid, h, XMBDNodeDataQuery::getMissPercent);
    }

    // 202로 바로 돌아오고 작업 스레드가 exclusive 잠금을 잡은 채 진행 범위를 갱신한 뒤 Run을 부릅니다(REQ-7).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.startRun(sid, h, LegacyHandles.DataQuery.class, x -> x.run, x -> {
            // Run의 반복 범위는 GetPBMin·GetPBMax만 갱신합니다. 호출자가 부르지 않아도 마지막 setFileStatus를 따릅니다.
            x.legacy.GetPBMin();
            x.legacy.GetPBMax();
            return x.legacy.Run();
        });
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

    // 진행 값·상태·중지는 잠금 없이 처리합니다(REQ-7).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN_STATUS)
    public RunStatus runStatus(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return concurrent(sid, h, x -> x.run.status(x.legacy.IsRunning()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.STOP_RUNNING)
    public ResponseEntity<Void> stopRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        concurrent(sid, h, x -> {
            x.legacy.StopRunning();
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MIN)
    public IntValue pbMin(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBMin()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MAX)
    public IntValue pbMax(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBMax()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_VALUE)
    public IntValue pbValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBValue()));
    }
}
