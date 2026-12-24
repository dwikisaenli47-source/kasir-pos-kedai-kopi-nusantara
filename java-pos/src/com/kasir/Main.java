package com.kasir;

import com.kasir.data.DatabaseManager;
import com.kasir.service.AuthService;
import com.kasir.service.AuthService.UserRole;
import com.kasir.service.PosService;
import com.kasir.ui.LoginDialog;
import com.kasir.ui.MainFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class Main {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        DatabaseManager db = DatabaseManager.getInstance();
        AuthService authService = new AuthService();
        PosService posService = new PosService();

        SwingUtilities.invokeLater(() -> {
            LoginDialog login = new LoginDialog(null, authService, db.getEngineLabel());
            login.setVisible(true);
            UserRole role = login.getAuthenticatedRole();
            if (role == null) {
                System.exit(0);
                return;
            }
            new MainFrame(role, db.getEngineLabel(), authService, posService).setVisible(true);
        });
    }
}
