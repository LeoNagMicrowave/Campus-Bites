package com.campusbites.ui;

import com.campusbites.service.MarketplaceService;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.text.AbstractDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AuthPanelTest {
    @TempDir Path directory;

    @Test void studentIdRejectsLettersAndMalformedPastes() throws Exception {
        var service = new MarketplaceService(directory, "campus.test");
        SwingUtilities.invokeAndWait(() -> {
            var panel = new AuthPanel(service, user -> {});
            JTextField student = findStudentId(panel);
            assertNotNull(student);
            var document = (AbstractDocument) student.getDocument();
            try {
                for (String invalid : new String[]{"letters", "12-1A-2525", "12142525", "12/14/2525", "12-14-25255"}) {
                    document.replace(0, document.getLength(), invalid, null);
                    assertEquals("", student.getText(), invalid);
                }
                for (char character : "12-14-2525".toCharArray()) {
                    document.insertString(document.getLength(), String.valueOf(character), null);
                }
                assertEquals("12-14-2525", student.getText());
                document.insertString(document.getLength(), "a", null);
                document.insertString(document.getLength(), "0", null);
                assertEquals("12-14-2525", student.getText());
                document.remove(document.getLength() - 1, 1);
                document.insertString(document.getLength(), "6", null);
                assertEquals("12-14-2526", student.getText());
                document.replace(0, document.getLength(), "00-00-0000", null);
                assertEquals("00-00-0000", student.getText());
            } catch (javax.swing.text.BadLocationException exception) {
                throw new AssertionError(exception);
            }
        });
    }

    private static JTextField findStudentId(Container parent) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JTextField field && "12-14-2525".equals(field.getClientProperty("JTextField.placeholderText"))) return field;
            if (child instanceof Container container) {
                JTextField found = findStudentId(container);
                if (found != null) return found;
            }
        }
        return null;
    }
}
