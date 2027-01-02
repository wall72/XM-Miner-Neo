package xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

import xmminer.xmapi.ComputeCheckValue;
import xmminer.xmapi.ComputeCodes;
import xmminer.xmclient.XMText;
import xmminer.xmclient.rest.RemoteDNodeColumnCompute;
import xmminer.xmclient.rest.XmApiException;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodetablemodel.XMDNodeColumnComputeTableModel;

// Column Compute 설정 창의 내용입니다(SPEC-20270102-column-compute REQ-2, REQ-3, D-12). 배치는 원본 화면을 따릅니다.
// JDialog는 headless에서 만들 수 없어, 테스트가 그대로 만들 수 있게 창과 나눕니다.
public class ColumnComputePanel extends JPanel
{
  private static final long serialVersionUID = 1L;

  // 수식에 그대로 넣는 기호와 함수 이름입니다. 화면 문구가 아니므로 번역하지 않습니다. 순서는 원본 화면과 같습니다.
  private static final String[] BUTTONS = {"+", "-", "*", "/", "abs", "acos", "asin", "atan", "cos", "exp", "floor",
      "IEEEremainder", "log", "max", "min", "pow", "random", "rint", "round", "sin", "sqrt", "tan", "toDegrees",
      "toRadians", "(", ")", ","};

  private static final Font FONT = new Font("Dialog", Font.PLAIN, 12);

  private final transient RemoteDNodeColumnCompute server;
  private final List<String> columns;
  private final JTextField nameField = new JTextField(20);
  private final JTextArea formulaArea = new JTextArea(4, 40);
  private final JTable table = new JTable();
  private boolean saved;

  // 안내를 띄우는 곳과 창을 닫는 곳입니다. 창과 headless 테스트가 바꿔 끼웁니다.
  public transient Consumer<String> notice = message -> JOptionPane.showMessageDialog(this, message,
      XMText.get("dnode.inputError"), JOptionPane.WARNING_MESSAGE);
  public transient Runnable close = () -> { };

  public ColumnComputePanel(RemoteDNodeColumnCompute server, String[] columns, String[] types, String name,
      String formula)
  {
    super(new BorderLayout(10, 10));
    this.server = server;
    this.columns = List.of(columns);
    setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
    add(createNamePanel(), BorderLayout.NORTH);
    add(createCenterPanel(columns, types), BorderLayout.CENTER);
    add(createFormulaPanel(), BorderLayout.SOUTH);
    nameField.setText(name);
    formulaArea.setText(formula);
  }

  // 확인으로 저장했는지입니다.
  public boolean isSaved()
  {
    return saved;
  }

  private static JLabel label(String key)
  {
    JLabel label = new JLabel(XMText.get(key));
    label.setFont(FONT);
    return label;
  }

  private static JButton button(String text, Runnable action)
  {
    JButton button = new JButton(text);
    button.setFont(FONT);
    button.setMargin(new Insets(2, 8, 2, 8));
    button.addActionListener(e -> action.run());
    return button;
  }

  private JPanel createNamePanel()
  {
    JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
    JLabel label = label("dnode.compute.name");
    label.setLabelFor(nameField);
    nameField.setFont(FONT);
    panel.add(label);
    panel.add(nameField);
    return panel;
  }

  private JPanel createCenterPanel(String[] columns, String[] types)
  {
    // 행이 없으면 원래 모델은 첫 행의 값으로 컬럼 타입을 찾다가 예외를 던집니다.
    XMDNodeColumnComputeTableModel model = new XMDNodeColumnComputeTableModel()
    {
      private static final long serialVersionUID = 1L;

      @Override
      public Class<?> getColumnClass(int column)
      {
        return String.class;
      }
    };
    model.setColumnList(columns);
    model.setColumnType(types);
    model.setModelValue();
    // @cc:careful 컬럼 이름은 CSV와 프로젝트 파일에서 옵니다. HTML로 그리면 창을 열기만 해도 img 주소로 요청이 나갑니다.
    // 모델의 컬럼은 모두 String이고, String은 Object의 렌더러를 씁니다.
    DefaultTableCellRenderer renderer = new DefaultTableCellRenderer();
    renderer.putClientProperty("html.disable", Boolean.TRUE);
    table.setDefaultRenderer(Object.class, renderer);
    table.setModel(model);
    table.setFont(FONT);
    table.getTableHeader().setFont(FONT);
    table.setRowHeight(table.getFontMetrics(FONT).getHeight() + 3);
    table.setPreferredScrollableViewportSize(new Dimension(360, 200));
    table.addMouseListener(new MouseAdapter()
    {
      @Override
      public void mouseClicked(MouseEvent e)
      {
        int row = table.rowAtPoint(e.getPoint());
        if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && row >= 0)
        {
          insertColumn(row);
        }
      }
    });

    JPanel buttons = new JPanel(new GridLayout(0, 3, 2, 2));
    for (String text : BUTTONS)
    {
      buttons.add(button(text, () -> insert(isFunction(text) ? text + "(" : text)));
    }

    JPanel panel = new JPanel(new GridBagLayout());
    JLabel columnLabel = label("dnode.compute.columns");
    columnLabel.setLabelFor(table);
    panel.add(columnLabel, new GridBagConstraints(0, 0, 1, 1, 1.0, 0.0,
        GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 5, 0), 0, 0));
    panel.add(label("dnode.compute.functions"), new GridBagConstraints(1, 0, 1, 1, 0.0, 0.0,
        GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 10, 5, 0), 0, 0));
    panel.add(new JScrollPane(table), new GridBagConstraints(0, 1, 1, 2, 1.0, 1.0,
        GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    panel.add(buttons, new GridBagConstraints(1, 1, 1, 1, 0.0, 0.0,
        GridBagConstraints.NORTH, GridBagConstraints.NONE, new Insets(0, 10, 0, 0), 0, 0));
    panel.add(button(XMText.get("dnode.compute.clear"), this::clearFormula), new GridBagConstraints(1, 2, 1, 1, 0.0, 1.0,
        GridBagConstraints.SOUTHEAST, GridBagConstraints.NONE, new Insets(10, 10, 0, 0), 0, 0));
    return panel;
  }

  private JPanel createFormulaPanel()
  {
    formulaArea.setFont(FONT);
    formulaArea.setLineWrap(true);
    formulaArea.getAccessibleContext().setAccessibleName(XMText.get("dnode.compute.formula"));
    ((AbstractDocument)formulaArea.getDocument()).setDocumentFilter(new SingleLineFilter());
    // 수식에는 Tab이 들어가지 않으므로 다른 입력란처럼 다음으로 옮겨 갑니다.
    formulaArea.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
    formulaArea.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);

    JPanel closing = new JPanel(new GridLayout(1, 0, 5, 0));
    closing.add(button(XMText.get("dnode.ok"), this::ok));
    closing.add(button(XMText.get("dnode.cancel"), () -> close.run()));
    JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    south.add(closing);

    JPanel panel = new JPanel(new BorderLayout(0, 10));
    panel.add(new JScrollPane(formulaArea), BorderLayout.CENTER);
    panel.add(south, BorderLayout.SOUTH);
    return panel;
  }

  // ---- 수식 넣기 ----

  private static boolean isFunction(String text)
  {
    return Character.isLetter(text.charAt(0)) && List.of(BUTTONS).contains(text);
  }

  private void insert(String text)
  {
    formulaArea.replaceSelection(text);
    formulaArea.requestFocusInWindow();
  }

  private void clearFormula()
  {
    formulaArea.setText("");
    formulaArea.requestFocusInWindow();
  }

  private void insertColumn(int row)
  {
    String text = formulaArea.getText();
    insert(reference(row, text.substring(0, formulaArea.getSelectionStart()),
        text.substring(formulaArea.getSelectionEnd())));
  }

  // before와 after 사이에 넣었을 때 서버가 이 행의 컬럼으로 읽는 표기입니다(D-6).
  private String reference(int row, String before, String after)
  {
    String name = columns.get(row);
    // 같은 이름은 앞의 컬럼을 가리키고, ]와 제어 문자는 []로도 쓸 수 없습니다. 이때는 별칭을 씁니다.
    boolean usable = columns.indexOf(name) == row && name.indexOf(']') < 0
        && name.chars().noneMatch(Character::isISOControl);
    String alias = "C" + row;
    String token = usable || columns.contains(alias) ? name : alias;
    boolean joined = !before.isEmpty() && isNamePart(before.codePointBefore(before.length()))
        || !after.isEmpty() && isNamePart(after.codePointAt(0))
        || after.stripLeading().startsWith("(");
    return isPlainName(token) && !isFunction(token) && !joined ? token : "[" + token + "]";
  }

  // 점은 상수의 일부입니다.
  private static boolean isNamePart(int c)
  {
    return c == '_' || c == '.' || Character.isLetterOrDigit(c);
  }

  private static boolean isPlainName(String name)
  {
    return !name.isEmpty() && !Character.isDigit(name.codePointAt(0))
        && name.codePoints().allMatch(c -> c == '_' || Character.isLetterOrDigit(c));
  }

  // 줄바꿈과 탭은 수식에 쓸 수 없습니다. 붙여 넣은 글자 사이에 있으면 공백 하나로 바꾸고, 그것만 치면 버립니다.
  private static final class SingleLineFilter extends DocumentFilter
  {
    private static String clean(String text)
    {
      return text == null || text.matches("\\p{IsControl}*") ? "" : text.replaceAll("\\p{IsControl}+", " ");
    }

    @Override
    public void insertString(FilterBypass bypass, int offset, String text, AttributeSet attributes)
        throws BadLocationException
    {
      bypass.insertString(offset, clean(text), attributes);
    }

    @Override
    public void replace(FilterBypass bypass, int offset, int length, String text, AttributeSet attributes)
        throws BadLocationException
    {
      bypass.replace(offset, length, clean(text), attributes);
    }
  }

  // ---- 확인 ----

  // 규칙에 맞지 않거나 저장하지 못하면 이유를 알리고 창을 그대로 둡니다(REQ-3).
  private void ok()
  {
    String name = nameField.getText();
    String formula = formulaArea.getText();
    try
    {
      ComputeCheckValue result = server.check(name, formula);
      if (!ComputeCodes.OK.equals(result.code()))
      {
        showViolation(result);
        return;
      }
      saved = server.saveSettings(name, formula) == 0;
    }
    catch (XmApiException e)
    {
      saved = false;
    }
    if (saved)
    {
      close.run();
    }
    else
    {
      notice.accept(XMText.get("dnode.compute.saveFailed"));
    }
  }

  private void showViolation(ComputeCheckValue result)
  {
    boolean inFormula = result.position() >= 0;
    if (inFormula)
    {
      formulaArea.setCaretPosition(Math.min(result.position(), formulaArea.getDocument().getLength()));
    }
    // 화면에는 위치를 1부터 센 값으로 보입니다.
    notice.accept(XMText.format("dnode.compute.error." + result.code(), result.position() + 1));
    (inFormula ? formulaArea : nameField).requestFocusInWindow();
  }
}
