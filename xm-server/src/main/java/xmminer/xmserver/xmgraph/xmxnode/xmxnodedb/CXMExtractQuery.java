package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// DB X노드의 SELECT를 만드는 하나뿐인 생성기입니다(SPEC-20261225-db-server-sql REQ-3, REQ-5, REQ-6).
// 화면 표시·미리보기·행 수·추출이 모두 이 결과를 씁니다. 이름은 호출하는 쪽(CXMDataDBModule.extractQuery)이
// 접속의 목록과 대조한 뒤에 넘깁니다.
final class CXMExtractQuery {

  // 외래 키 하나: 제약 이름, 참조하는 테이블, 참조되는 테이블, {참조하는 열, 참조되는 열}의 쌍(제약의 열 순서).
  static final class ForeignKey {
    final String name;
    final String child;
    final String parent;
    final List<String[]> columns = new ArrayList<>();

    ForeignKey(String name, String child, String parent) {
      this.name = name;
      this.child = child;
      this.parent = parent;
    }
  }

  final String sql;
  final String from;        // "FROM ... [WHERE ...]": 행 수 질의도 같은 절을 씁니다.
  final String[] aliases;   // 따옴표를 붙인 결과 열 이름

  private CXMExtractQuery(String select, String from, String[] aliases) {
    this.sql = select + " " + from;
    this.from = from;
    this.aliases = aliases;
  }

  private static String quote(String name) {
    return "\"" + name + "\"";
  }

  private static String qualified(String table, String column) {
    return quote(table) + "." + quote(column);
  }

  // colList는 "테이블.열", tables는 겹치지 않는 테이블, keys는 tables 안의 서로 다른 두 테이블을 잇는 외래 키입니다.
  static CXMExtractQuery of(String[] colList, String[] tables, List<ForeignKey> keys) throws JavaException {
    String[] aliases = new String[colList.length];
    StringBuilder select = new StringBuilder("SELECT ");
    for (int i = 0; i < colList.length; i++) {
      int dot = colList[i].indexOf('.');
      aliases[i] = quote("C" + (i + 1));
      if (i > 0) select.append(", ");
      select.append(qualified(colList[i].substring(0, dot), colList[i].substring(dot + 1)))
          .append(" AS ").append(aliases[i]);
    }

    StringBuilder from = new StringBuilder("FROM ");
    for (int i = 0; i < tables.length; i++) {
      if (i > 0) from.append(", ");
      from.append(quote(tables[i]));
    }

    requireOneKeyPerPair(keys);
    requireConnected(tables, keys);

    // 선택 순서와 무관하게 같은 조건이 되도록 테이블 이름 순서로 씁니다.
    List<ForeignKey> ordered = new ArrayList<>(keys);
    Comparator<ForeignKey> byChild = Comparator.comparing(k -> k.child);
    Collections.sort(ordered, byChild.thenComparing(k -> k.parent));
    String join = " WHERE ";
    for (ForeignKey key : ordered) {
      for (String[] pair : key.columns) {
        from.append(join).append(qualified(key.child, pair[0])).append(" = ").append(qualified(key.parent, pair[1]));
        join = " AND ";
      }
    }
    return new CXMExtractQuery(select.toString(), from.toString(), aliases);
  }

  private static void requireOneKeyPerPair(List<ForeignKey> keys) throws JavaException {
    Set<String> pairs = new HashSet<>();
    for (ForeignKey key : keys) {
      String pair = key.child.compareTo(key.parent) < 0 ? key.child + "." + key.parent : key.parent + "." + key.child;
      if (!pairs.add(pair)) {
        throw new JavaException("There is more than one foreign key between two of the selected tables.");
      }
    }
  }

  private static void requireConnected(String[] tables, List<ForeignKey> keys) throws JavaException {
    Set<String> reached = new HashSet<>();
    reached.add(tables[0]);
    boolean grew = true;
    while (grew) {
      grew = false;
      for (ForeignKey key : keys) {
        if (reached.contains(key.child) != reached.contains(key.parent)) {
          reached.add(key.child);
          reached.add(key.parent);
          grew = true;
        }
      }
    }
    if (reached.size() != tables.length) {
      throw new JavaException("The selected tables are not all connected by foreign keys.");
    }
  }
}
