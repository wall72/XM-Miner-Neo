package xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EtchedBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import xmminer.xmapi.EpisodeCodes;
import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmclient.XMText;
import xmminer.xmclient.rest.RemoteMNodeEpisodeRule;
import xmminer.xmclient.rest.XmApiException;

// Episode Rule 설정 창의 내용입니다(SPEC-20270102-episode-rule REQ-2, REQ-3). 모양은 Sequence Rule의 설정 창을 따릅니다.
// JDialog는 headless에서 만들 수 없어, 테스트가 그대로 만들 수 있게 창과 나눕니다.
public class EpisodeRulePanel extends JPanel
{
  private static final long serialVersionUID = 1L;

  private static final Font FONT = new Font("Dialog", Font.PLAIN, 12);
  // 화면 순서이고, 서버에는 code를 보냅니다.
  private static final List<String> UNITS = List.of(EpisodeCodes.SECOND, EpisodeCodes.MINUTE, EpisodeCodes.HOUR,
      EpisodeCodes.DAY);

  private final transient RemoteMNodeEpisodeRule server;
  private final String[] columns;
  private final JTable table = new JTable();
  // 고른 컬럼입니다. 입력란은 줄바꿈을 공백으로 바꿔 보이므로 이름은 따로 둡니다.
  private String timeField;
  private String eventField;
  private final JTextField timeText = new JTextField(12);
  private final JTextField eventText = new JTextField(12);
  private final JTextField windowText = new JTextField(10);
  private final JComboBox<String> unitBox = new JComboBox<>();
  private final JTextField frequencyText = new JTextField(10);
  private final JTextField confidenceText = new JTextField(10);
  private final JComboBox<Integer> lengthBox = new JComboBox<>(new Integer[] {2, 3, 4, 5, 6, 7, 8});
  private boolean saved;

  // 안내를 띄우는 곳과 창을 닫는 곳입니다. 창과 headless 테스트가 바꿔 끼웁니다.
  public transient Consumer<String> notice = message -> JOptionPane.showMessageDialog(this, message,
      XMText.get("mnode.inputError"), JOptionPane.WARNING_MESSAGE);
  public transient Runnable close = () -> { };

  public EpisodeRulePanel(RemoteMNodeEpisodeRule server, String[] columns, String[] types,
      EpisodeSettingRequest settings)
  {
    super(new BorderLayout());
    this.server = server;
    this.columns = columns;
    JLabel banner = new JLabel(new ImageIcon(EpisodeRulePanel.class.getResource(
        "/xmminer/xmclient/images/epi_banner.jpg")));
    banner.setBorder(BorderFactory.createEtchedBorder());
    add(banner, BorderLayout.NORTH);
    JPanel center = new JPanel(new BorderLayout());
    center.add(createFieldPanel(types), BorderLayout.CENTER);
    center.add(createParameterPanel(), BorderLayout.SOUTH);
    add(center, BorderLayout.CENTER);
    add(createClosingPanel(), BorderLayout.SOUTH);
    show(settings);
  }

  // 확인으로 저장했는지입니다.
  public boolean isSaved()
  {
    return saved;
  }

  private void show(EpisodeSettingRequest s)
  {
    timeField = s.timeField();
    eventField = s.eventField();
    timeText.setText(timeField);
    eventText.setText(eventField);
    windowText.setText(s.window());
    unitBox.setSelectedIndex(Math.max(0, UNITS.indexOf(s.unit())));
    frequencyText.setText(s.minFrequency());
    confidenceText.setText(s.minConfidence());
    lengthBox.setSelectedItem(s.maxLength());
  }

  // ---- 배치 ----

  private static TitledBorder titled(String key)
  {
    return new TitledBorder(new EtchedBorder(EtchedBorder.RAISED, Color.white, new Color(142, 142, 142)),
        XMText.get(key));
  }

  private static JLabel label(String key, JComponent target)
  {
    JLabel label = new JLabel(XMText.get(key));
    label.setFont(FONT);
    label.setLabelFor(target);
    target.setFont(FONT);
    return label;
  }

  private static GridBagConstraints at(int x, int y, int anchor)
  {
    return new GridBagConstraints(x, y, 1, 1, 0.0, 0.0, anchor, GridBagConstraints.NONE, new Insets(3, 5, 3, 5), 0, 0);
  }

  private JPanel createFieldPanel(String[] types)
  {
    DefaultTableModel model = new DefaultTableModel(new String[] {XMText.get("mnode.col.number"),
        XMText.get("mnode.col.name"), XMText.get("mnode.col.type")}, 0)
    {
      private static final long serialVersionUID = 1L;

      @Override
      public boolean isCellEditable(int row, int column)
      {
        return false;
      }
    };
    for (int i = 0; i < columns.length; i++)
    {
      model.addRow(new String[] {String.valueOf(i + 1), columns[i], types[i]});
    }
    // @cc:careful 컬럼 이름은 CSV와 프로젝트 파일에서 옵니다. HTML로 그리면 창을 열기만 해도 img 주소로 요청이 나갑니다.
    // 모델의 컬럼은 모두 Object이므로 이 렌더러를 씁니다.
    DefaultTableCellRenderer renderer = new DefaultTableCellRenderer();
    renderer.putClientProperty("html.disable", Boolean.TRUE);
    table.setDefaultRenderer(Object.class, renderer);
    table.setModel(model);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.setFont(FONT);
    table.getTableHeader().setFont(FONT);
    table.setRowHeight(table.getFontMetrics(FONT).getHeight() + 3);
    table.getColumnModel().getColumn(0).setPreferredWidth(50);
    table.getColumnModel().getColumn(1).setPreferredWidth(150);
    table.getColumnModel().getColumn(2).setPreferredWidth(100);
    table.setPreferredScrollableViewportSize(new Dimension(300, 150));

    JPanel panel = new JPanel(new GridBagLayout());
    panel.setBorder(titled("mnode.db.fields"));
    panel.add(new JScrollPane(table), new GridBagConstraints(0, 0, 1, 5, 1.0, 1.0, GridBagConstraints.CENTER,
        GridBagConstraints.BOTH, new Insets(3, 5, 5, 5), 0, 0));
    addPicker(panel, 0, "mnode.timeField", "mnode.episode.selectTime", timeText, () -> timeField = picked(timeText));
    addPicker(panel, 2, "mnode.episode.eventField", "mnode.episode.selectEvent", eventText,
        () -> eventField = picked(eventText));
    // 위쪽에 모이게 남는 높이를 받습니다.
    panel.add(new JPanel(), new GridBagConstraints(2, 4, 1, 1, 0.0, 1.0, GridBagConstraints.CENTER,
        GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
    return panel;
  }

  private void addPicker(JPanel panel, int y, String labelKey, String buttonKey, JTextField text, Runnable pick)
  {
    text.setEditable(false);
    JButton arrow = new JButton("→");
    arrow.setFont(FONT);
    arrow.setMargin(new Insets(2, 2, 2, 2));
    arrow.setToolTipText(XMText.get(buttonKey));
    arrow.getAccessibleContext().setAccessibleName(XMText.get(buttonKey));
    arrow.addActionListener(e -> {
      if (table.getSelectedRow() >= 0)
      {
        pick.run();
      }
    });
    panel.add(label(labelKey, text), at(2, y, GridBagConstraints.WEST));
    panel.add(arrow, at(1, y + 1, GridBagConstraints.CENTER));
    panel.add(text, at(2, y + 1, GridBagConstraints.WEST));
  }

  private String picked(JTextField text)
  {
    String name = columns[table.getSelectedRow()];
    text.setText(name);
    return name;
  }

  private JPanel createParameterPanel()
  {
    for (String unit : UNITS)
    {
      unitBox.addItem(XMText.get("mnode.episode.unit." + unit));
    }
    unitBox.setFont(FONT);
    unitBox.getAccessibleContext().setAccessibleName(XMText.get("mnode.episode.unit"));

    JPanel panel = new JPanel(new GridBagLayout());
    panel.setBorder(titled("mnode.db.variables"));
    addParameter(panel, 0, "mnode.episode.window", windowText, unitBox);
    JLabel hint = new JLabel(XMText.get("mnode.episode.secondHint"));
    hint.setFont(FONT);
    GridBagConstraints wide = at(1, 1, GridBagConstraints.WEST);
    wide.gridwidth = 2;
    panel.add(hint, wide);
    addParameter(panel, 2, "mnode.episode.minFrequency", frequencyText, percent());
    addParameter(panel, 3, "mnode.minConfidence", confidenceText, percent());
    addParameter(panel, 4, "mnode.episode.maxLength", lengthBox, null);
    return panel;
  }

  private static JLabel percent()
  {
    JLabel label = new JLabel("%");
    label.setFont(FONT);
    return label;
  }

  private static void addParameter(JPanel panel, int y, String key, JComponent input, JComponent unit)
  {
    panel.add(label(key, input), at(0, y, GridBagConstraints.WEST));
    panel.add(input, at(1, y, GridBagConstraints.WEST));
    if (unit != null)
    {
      GridBagConstraints c = at(2, y, GridBagConstraints.WEST);
      c.weightx = 1.0;
      panel.add(unit, c);
    }
  }

  private JPanel createClosingPanel()
  {
    JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
    panel.setBorder(BorderFactory.createEtchedBorder());
    panel.add(button("mnode.ok", this::ok));
    panel.add(button("mnode.cancel", () -> close.run()));
    return panel;
  }

  private static JButton button(String key, Runnable action)
  {
    JButton button = new JButton(XMText.get(key));
    button.setFont(FONT);
    button.setBorder(BorderFactory.createRaisedBevelBorder());
    button.setPreferredSize(new Dimension(90, 29));
    button.addActionListener(e -> action.run());
    return button;
  }

  // ---- 확인 ----

  private EpisodeSettingRequest settings()
  {
    return new EpisodeSettingRequest(timeField, eventField, windowText.getText().trim(),
        UNITS.get(unitBox.getSelectedIndex()), frequencyText.getText().trim(), confidenceText.getText().trim(),
        (Integer)lengthBox.getSelectedItem());
  }

  // 규칙에 맞지 않거나 저장하지 못하면 이유를 알리고 창을 그대로 둡니다(REQ-3).
  private void ok()
  {
    EpisodeSettingRequest settings = settings();
    try
    {
      String code = server.check(settings).code();
      if (!EpisodeCodes.OK.equals(code))
      {
        notice.accept(XMText.get("mnode.episode.error." + code));
        inputOf(code).requestFocusInWindow();
        return;
      }
      saved = server.saveSettings(settings) == EpisodeCodes.RESULT_OK;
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

  // code가 가리키는 항목입니다. 두 필드는 표에서 고르므로 표로 갑니다.
  private JComponent inputOf(String code)
  {
    return switch (code)
    {
      case EpisodeCodes.WINDOW_INVALID, EpisodeCodes.WINDOW_TOO_LARGE -> windowText;
      case EpisodeCodes.UNIT_INVALID -> unitBox;
      case EpisodeCodes.FREQUENCY_INVALID -> frequencyText;
      case EpisodeCodes.CONFIDENCE_INVALID -> confidenceText;
      case EpisodeCodes.LENGTH_INVALID -> lengthBox;
      default -> table;
    };
  }
}
