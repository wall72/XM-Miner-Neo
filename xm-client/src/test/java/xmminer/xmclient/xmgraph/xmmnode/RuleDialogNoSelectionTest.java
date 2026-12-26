package xmminer.xmclient.xmgraph.xmmnode;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.event.ActionEvent;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.AbstractTableModel;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// SPEC-20261226-visible-defects AC-6 (REQ-11)
// 대화상자 생성자는 headless에서 창을 만들 수 없어, 생성자 없이 잡고 → 버튼이 쓰는 필드만 채웁니다.
class RuleDialogNoSelectionTest {

    private static final String ASSOCIATION = "xmmnodeassociationrule.assoInputDialog";
    private static final String SEQUENCE = "xmmnodesequencerule.seqInputDialog";

    private static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Object allocate(Class<?> type) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Object unsafe = field(unsafeClass, "theUnsafe").get(null);
        return unsafeClass.getMethod("allocateInstance", Class.class).invoke(unsafe, type);
    }

    private static final class Dialog {
        final Class<?> type;
        final Object dialog;
        final JTable table = new JTable();
        final JTextField text = new JTextField("before");

        Dialog(String name, String modelField, String textField, int nameColumn) throws Exception {
            type = Class.forName(RuleDialogNoSelectionTest.class.getPackageName() + "." + name);
            dialog = allocate(type);
            Class<?> modelType = field(type, modelField).getType();
            Constructor<?> constructor = modelType.getDeclaredConstructor();
            constructor.setAccessible(true);
            AbstractTableModel model = (AbstractTableModel) constructor.newInstance();
            Object[] row = {"1", "x", "y", "STRING"};
            row[nameColumn] = "picked";
            field(modelType, "i_data").set(model, new Object[][] {row});
            field(modelType, "num_attributes").set(model, 1);
            field(type, modelField).set(dialog, model);
            table.setModel(model);
            field(type, "jTable1").set(dialog, table);
            field(type, textField).set(dialog, text);
        }

        void press(String button) throws Exception {
            Method method = type.getDeclaredMethod(button + "_actionPerformed", ActionEvent.class);
            method.setAccessible(true);
            method.invoke(dialog, (Object) null);
        }
    }

    @ParameterizedTest
    @CsvSource({
        ASSOCIATION + ",assoModel,jTextField4,2,jButton6,transIDFld",
        ASSOCIATION + ",assoModel,jTextField5,2,jButton7,targetFld",
        SEQUENCE + ",seqModel,jTextField4,1,jButton6,transIDFld",
        SEQUENCE + ",seqModel,jTextField5,1,jButton7,targetFld",
        SEQUENCE + ",seqModel,jTextField6,1,jButton8,timeFld"
    })
    void arrowWithoutASelectedRowChangesNothing(String dialogName, String model, String text, int column,
            String button, String target) throws Exception {
        Dialog dialog = new Dialog(dialogName, model, text, column);
        field(dialog.type, target).set(dialog.dialog, "kept");

        assertDoesNotThrow(() -> dialog.press(button));

        assertEquals("before", dialog.text.getText());
        assertEquals("kept", field(dialog.type, target).get(dialog.dialog));

        // 첫 행(0)을 고르면 그 컬럼 이름이 들어갑니다.
        dialog.table.setRowSelectionInterval(0, 0);
        dialog.press(button);

        assertEquals("picked", dialog.text.getText());
        assertEquals("picked", field(dialog.type, target).get(dialog.dialog));
    }
}
