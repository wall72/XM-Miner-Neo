package xmminer.xmserver.rest;

import java.util.Arrays;
import java.util.Objects;

import xmminer.xmapi.ColumnInfoDto;
import xmminer.xmapi.DirectoryEntryDto;
import xmminer.xmapi.EnumerationDto;
import xmminer.xmapi.FilePathDto;
import xmminer.xmapi.XNodeFileInfoDto;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.ColumnInfoType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.DirectoryType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.EnumerationType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// 파일 X노드 레거시 타입과 xm-api record 사이의 변환기(SPEC-20261224-rest-file-xnode REQ-11, D-1, D-8).
// 서버 컨트롤러와 클라이언트 프록시가 함께 씁니다(C12에서 타입과 함께 옮김). null과 null 원소는 그대로이고, 배열은
// 복사합니다. Java 직렬화는 쓰지 않습니다.
public final class FileNodeDtos {

    private FileNodeDtos() {
    }

    private static String[] copy(String[] a) {
        return a == null ? null : a.clone();
    }

    public static FilePathDto toDto(FilePath f) {
        return f == null ? null : new FilePathDto(copy(f.path), f.filename);
    }

    public static FilePath fromDto(FilePathDto f) {
        return f == null ? null : new FilePath(copy(f.path()), f.filename());
    }

    private static ColumnInfoDto[] columnsToDto(ColumnInfoType[] cs) {
        if (cs == null) {
            return null;
        }
        ColumnInfoDto[] out = new ColumnInfoDto[cs.length];
        for (int i = 0; i < cs.length; i++) {
            ColumnInfoType c = cs[i];
            out[i] = c == null ? null : new ColumnInfoDto(c.name, c.type, c.use);
        }
        return out;
    }

    private static ColumnInfoType[] columnsFromDto(ColumnInfoDto[] cs) {
        if (cs == null) {
            return null;
        }
        ColumnInfoType[] out = new ColumnInfoType[cs.length];
        for (int i = 0; i < cs.length; i++) {
            ColumnInfoDto c = cs[i];
            out[i] = c == null ? null : new ColumnInfoType(c.name(), c.type(), c.use());
        }
        return out;
    }

    private static EnumerationDto[] enumsToDto(EnumerationType[] es) {
        if (es == null) {
            return null;
        }
        EnumerationDto[] out = new EnumerationDto[es.length];
        for (int i = 0; i < es.length; i++) {
            EnumerationType e = es[i];
            out[i] = e == null ? null : new EnumerationDto(e.key, copy(e.values));
        }
        return out;
    }

    private static EnumerationType[] enumsFromDto(EnumerationDto[] es) {
        if (es == null) {
            return null;
        }
        EnumerationType[] out = new EnumerationType[es.length];
        for (int i = 0; i < es.length; i++) {
            EnumerationDto e = es[i];
            out[i] = e == null ? null : new EnumerationType(e.key(), copy(e.values()));
        }
        return out;
    }

    public static XNodeFileInfoDto toDto(XMXNodeFileInfo i) {
        if (i == null) {
            return null;
        }
        return new XNodeFileInfoDto(toDto(i.srcdata), i.columnNameLinePointer, i.ignoreLinePointer, toDto(i.hdrdata),
                i.delimiter, i.datePattern, i.numberOfColumns, columnsToDto(i.columnInfo), enumsToDto(i.enumList),
                i.nullvalue);
    }

    public static XMXNodeFileInfo fromDto(XNodeFileInfoDto d) {
        if (d == null) {
            return null;
        }
        return new XMXNodeFileInfo(fromDto(d.srcdata()), d.columnNameLinePointer(), d.ignoreLinePointer(),
                fromDto(d.hdrdata()), d.delimiter(), d.datePattern(), d.numberOfColumns(),
                columnsFromDto(d.columnInfo()), enumsFromDto(d.enumList()), d.nullvalue());
    }

    // 서버 값을 클라이언트가 가진 객체에 복사합니다(D-1: 같은 프로세스 안에서는 서버와 대화상자가 객체 하나를 공유).
    // FilePath는 객체 안의 값을 바꾸고(레거시 parcing의 hdrdata.filename = ""처럼), 열·열거 배열은 내용이 다를 때만
    // 새 배열로 바꿉니다(레거시가 바꿀 때 새 배열을 만드는 것과 같음). 그래서 바뀌지 않은 원소는 같은 객체로 남습니다.
    public static void copyInto(XNodeFileInfoDto from, XMXNodeFileInfo to) {
        to.srcdata = copyInto(from.srcdata(), to.srcdata);
        to.columnNameLinePointer = from.columnNameLinePointer();
        to.ignoreLinePointer = from.ignoreLinePointer();
        to.hdrdata = copyInto(from.hdrdata(), to.hdrdata);
        to.delimiter = from.delimiter();
        to.datePattern = from.datePattern();
        to.numberOfColumns = from.numberOfColumns();
        ColumnInfoType[] columns = columnsFromDto(from.columnInfo());
        if (!Arrays.equals(columns, to.columnInfo)) {
            to.columnInfo = columns;
        }
        if (!sameEnums(from.enumList(), to.enumList)) {
            to.enumList = enumsFromDto(from.enumList());
        }
        to.nullvalue = from.nullvalue();
    }

    // 레거시 EnumerationType.equals는 values가 null이면 NullPointerException이라 직접 비교합니다.
    private static boolean sameEnums(EnumerationDto[] a, EnumerationType[] b) {
        if (a == null || b == null) {
            return a == null && b == null;
        }
        if (a.length != b.length) {
            return false;
        }
        for (int i = 0; i < a.length; i++) {
            if (a[i] == null || b[i] == null) {
                if (a[i] != null || b[i] != null) {
                    return false;
                }
            } else if (!Objects.equals(a[i].key(), b[i].key) || !Arrays.equals(a[i].values(), b[i].values)) {
                return false;
            }
        }
        return true;
    }

    private static FilePath copyInto(FilePathDto from, FilePath to) {
        if (from == null) {
            return null;
        }
        if (to == null) {
            return fromDto(from);
        }
        if (!Arrays.equals(from.path(), to.path)) {
            to.path = copy(from.path());
        }
        to.filename = from.filename();
        return to;
    }

    public static DirectoryEntryDto[] toDto(DirectoryType[] ds) {
        if (ds == null) {
            return null;
        }
        DirectoryEntryDto[] out = new DirectoryEntryDto[ds.length];
        for (int i = 0; i < ds.length; i++) {
            DirectoryType d = ds[i];
            out[i] = d == null ? null
                    : new DirectoryEntryDto(d.nodeName, d.nodeType, d.nodeSize, d.nodeDate, copy(d.childnodeNames));
        }
        return out;
    }

    public static DirectoryType[] fromDto(DirectoryEntryDto[] ds) {
        if (ds == null) {
            return null;
        }
        DirectoryType[] out = new DirectoryType[ds.length];
        for (int i = 0; i < ds.length; i++) {
            DirectoryEntryDto d = ds[i];
            out[i] = d == null ? null
                    : new DirectoryType(d.nodeName(), d.nodeType(), d.nodeSize(), d.nodeDate(),
                            copy(d.childnodeNames()));
        }
        return out;
    }
}
