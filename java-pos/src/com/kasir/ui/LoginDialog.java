package com.kasir.ui;

import com.kasir.service.AuthService;
import com.kasir.service.AuthService.UserRole;
import com.kasir.util.FormatUtil;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;

public class LoginDialog extends JDialog {
    private final AuthService authService;
    private final JComboBox<UserRole> roleCombo = new JComboBox<>(UserRole.values());
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JLabel errorLabel = new JLabel(" ");
    private UserRole authenticatedRole;

    public LoginDialog(Frame owner, AuthService authService, String engineLabel) {
        super(owner, "Masuk — " + FormatUtil.STORE_NAME, true);
        this.authService = authService;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Theme.BG_WARM);
        root.setBorder(BorderFactory.createEmptyBorder(22, 26, 18, 26));

        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.setOpaque(false);
        JLabel title = new JLabel(FormatUtil.STORE_NAME + " (Java Swing POS)");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.PRIMARY_DARK);
        JLabel sub = new JLabel("Pilih mode peran & masukkan password • DB: " + engineLabel);
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.TEXT_MUTED);
        header.add(title, BorderLayout.NORTH);
        header.add(sub, BorderLayout.SOUTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.CARD);
        form.setBorder(Theme.cardBorder());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 6, 6, 6);
        gc.fill = GridBagConstraints.HORIZONTAL;

        gc.gridx = 0; gc.gridy = 0; gc.weightx = 0.32;
        JLabel roleLbl = new JLabel("Mode Peran");
        roleLbl.setFont(Theme.FONT_BOLD);
        form.add(roleLbl, gc);

        gc.gridx = 1; gc.weightx = 0.68;
        roleCombo.setFont(Theme.FONT_BODY);
        form.add(roleCombo, gc);

        gc.gridx = 0; gc.gridy = 1; gc.weightx = 0.32;
        JLabel pwLbl = new JLabel("Password / PIN");
        pwLbl.setFont(Theme.FONT_BOLD);
        form.add(pwLbl, gc);

        gc.gridx = 1; gc.weightx = 0.68;
        passwordField.setFont(Theme.FONT_BODY);
        passwordField.setPreferredSize(new Dimension(220, 34));
        passwordField.addActionListener(e -> attemptLogin());
        form.add(passwordField, gc);

        gc.gridx = 0; gc.gridy = 2; gc.gridwidth = 2;
        errorLabel.setFont(Theme.FONT_SMALL);
        errorLabel.setForeground(Theme.DANGER);
        form.add(errorLabel, gc);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = Theme.outlineButton("Keluar");
        cancelBtn.addActionListener(e -> dispose());
        JButton loginBtn = Theme.primaryButton("Masuk");
        loginBtn.addActionListener(e -> attemptLogin());
        actions.add(cancelBtn);
        actions.add(loginBtn);

        root.add(header, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
        setMinimumSize(new Dimension(460, 260));
        setLocationRelativeTo(owner);
        passwordField.requestFocusInWindow();
    }

    private void attemptLogin() {
        UserRole selected = (UserRole) roleCombo.getSelectedItem();
        String pw = new String(passwordField.getPassword());
        UserRole result = authService.authenticate(selected, pw);
        if (result == null) {
            errorLabel.setText("Password salah atau tidak memiliki akses ke mode tersebut.");
            passwordField.selectAll();
            return;
        }
        authenticatedRole = result;
        dispose();
    }

    public UserRole getAuthenticatedRole() {
        return authenticatedRole;
    }
}
