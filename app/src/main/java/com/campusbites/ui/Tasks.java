package com.campusbites.ui;

import java.awt.Component;
import java.awt.Window;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.*;
import com.campusbites.service.AccessDeniedException;

/** Runs blocking work outside Swing's event dispatch thread. */
public final class Tasks {
    public interface FailureFeedback { void failed(String message); }
    private Tasks() {}
    public static <T> void run(Component owner, Callable<T> task, Consumer<T> success) {
        run(owner, task, success, () -> {});
    }
    public static <T> void run(Component owner, Callable<T> task, Consumer<T> success, Runnable finished) {
        Window window = owner instanceof Window w ? w : owner == null ? null : SwingUtilities.getWindowAncestor(owner);
        AppWindow app = window instanceof AppWindow a ? a : null;
        long generation = app == null ? -1 : app.sessionGeneration();
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return task.call(); }
            @Override protected void done() {
                if (app != null && app.sessionGeneration() != generation) return;
                try { success.accept(get()); }
                catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
                catch (ExecutionException ex) { error(owner, ex.getCause()); }
                catch (RuntimeException ex) { error(owner, ex); }
                finally { finished.run(); }
            }
        }.execute();
    }
    public static void error(Component owner, Throwable failure) {
        if (owner != null && !owner.isShowing()) return;
        Logger.getLogger(Tasks.class.getName()).log(Level.WARNING, "Application operation failed", failure);
        String message = failure instanceof IllegalArgumentException ? failure.getMessage()
                : "We couldn't finish that action. Please try again. Check that the application data folder is accessible.";
        if (owner instanceof FailureFeedback feedback) feedback.failed(message);
        JOptionPane.showMessageDialog(owner, message, "Campus Bites", JOptionPane.WARNING_MESSAGE);
        if (failure instanceof AccessDeniedException denied && (denied.code().equals("SUSPENDED") || denied.code().equals("SESSION_EXPIRED"))) {
            Window window = owner instanceof Window w ? w : owner == null ? null : SwingUtilities.getWindowAncestor(owner);
            if (window instanceof AppWindow app) app.refreshSession();
        }
    }
}
