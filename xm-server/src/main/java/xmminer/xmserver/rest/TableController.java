package xmminer.xmserver.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.NamesRequest;
import xmminer.xmapi.RowsRequest;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.StringValue;
import xmminer.xmapi.TableOpenRequest;
import xmminer.xmserver.xmlib.XMBCORBATable;

// 표(XMBCORBATable) 핸들 엔드포인트(SPEC-20261223-rest-table-vnode REQ-3, REQ-5, REQ-12, D-5, D-11).
// 메서드 10개(Initialize는 열기, Finalize는 닫기)를 메서드마다 경로 하나로 두고 모두 exclusive로 부릅니다.
@RestController
public class TableController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.TABLES;
    static final String HANDLE = HANDLES + "/{h}";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public TableController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    private <R> R call(String sid, String h, java.util.function.Function<XMBCORBATable, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.Table.class, t -> f.apply(t.legacy));
    }

    // 클라이언트가 보낸 projectPath는 쓰지 않고 앱 홈의 <minerdir>/xmminer/user/를 넘깁니다(REQ-12, D-11).
    // SaveAllRows는 그 아래 <project>/out/server_table<id>.csv에 씁니다.
    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid, @RequestBody TableOpenRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.metaFilename());
        String userPath = ProjectNamePolicy.userPath();
        int[] result = new int[1];
        String h = calls.open(sid, () -> {
            XMBCORBATable t = factory.newTable();
            result[0] = t.Initialize(userPath, req.projectName(), req.metaFilename(), req.id());
            return new LegacyHandles.Table(t);
        });
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, result[0]));
    }

    @DeleteMapping(HANDLE)
    public ResponseEntity<Void> close(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.close(sid, h, LegacyHandles.Table.class, t -> t.legacy.Finalize());
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PROFILE)
    public StringValue profile(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        return new StringValue(call(sid, h, t -> t.GetProfile(req.name())));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PROFILES)
    public StringArrayValue profiles(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        return new StringArrayValue(call(sid, h, t -> t.GetProfiles(req.name())));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_NAMES)
    public StringArrayValue columnNames(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringArrayValue(call(sid, h, XMBCORBATable::GetColumnNames));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.NUMBER_OF_ROWS)
    public IntValue numberOfRows(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(call(sid, h, XMBCORBATable::GetNumberOfRows));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.QUERY_COLUMNS)
    public IntValue queryColumns(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NamesRequest req) {
        return new IntValue(call(sid, h, t -> t.SetQueryColumns(req.names())));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.ROWS)
    public StringTableValue rows(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody RowsRequest req) {
        return new StringTableValue(call(sid, h, t -> t.GetRows(req.start(), req.count())));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.ALL_ROWS)
    public StringTableValue allRows(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringTableValue(call(sid, h, XMBCORBATable::GetAllRows));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SAVE_ALL_ROWS)
    public ResponseEntity<Void> saveAllRows(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        call(sid, h, t -> {
            t.SaveAllRows();
            return null;
        });
        return ResponseEntity.noContent().build();
    }
}
