package com.campusbites.ui;

import com.campusbites.model.User;
import java.awt.*;
import javax.swing.*;

/** Restricted authentication never exposes the marketplace navigation. */
public final class RestrictedPanel extends JPanel {
    public RestrictedPanel(AppWindow app, User user) {
        super(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(32, 32, 32, 32));
        Theme.Card card = new Theme.Card();
        card.setPreferredSize(new Dimension(620, 380));
        JPanel content = Theme.column();
        content.add(Theme.heading("CAMPUS BITES", 30)); content.add(Box.createVerticalStrut(24));
        content.add(Theme.status("Account suspended")); content.add(Box.createVerticalStrut(16));
        content.add(Theme.prose("Hi " + user.fullName() + ". Your account is temporarily restricted. Your orders, messages, seller approval, and history are preserved."));
        content.add(Box.createVerticalStrut(16)); content.add(Theme.heading("Administrator's reason", 18));
        content.add(Theme.scroll(Theme.prose(user.suspensionReason() == null ? "Please contact the classroom administrator." : user.suspensionReason())));
        card.add(content);
        card.add(Theme.row(Theme.primary("Refresh account status", app::refreshSession), Theme.button("Log out", app::logout)), BorderLayout.SOUTH);
        add(card);
    }
}
