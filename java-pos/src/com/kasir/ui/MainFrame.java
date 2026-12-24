package com.kasir.ui;

import com.kasir.service.AuthService;
import com.kasir.service.AuthService.UserRole;
import com.kasir.service.PosService;
import com.kasir.util.FormatUtil;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

public class MainFrame extends JFrame {
    public MainFrame(UserRole role, String engineLabel, AuthService authService, PosService posService) {
        super(FormatUtil.STORE_NAME + " — Java Swing POS");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1280, 800);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG_WARM);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.CARD);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_WARM),
                BorderFactory.createEmptyBorder(10, 16, 10, 16)
        ));

        JLabel title = new JLabel(FormatUtil.STORE_NAME + "  •  Mode: " + role.getLabel());
        title.setFont(Theme.FONT_HEADING);
        title.setForeground(Theme.PRIMARY_DARK);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        JLabel dbBadge = new JLabel("  DB: " + engineLabel + "  ");
        dbBadge.setOpaque(true);
        dbBadge.setBackground(Theme.EMERALD_SOFT);
        dbBadge.setForeground(Theme.EMERALD);
        dbBadge.setFont(Theme.FONT_SMALL);
        dbBadge.setBorder(BorderFactory.createLineBorder(Theme.EMERALD_BRIGHT, 1, true));

        JButton switchBtn = Theme.outlineButton("Kunci / Ganti Mode");
        switchBtn.addActionListener(e -> {
            LoginDialog dlg = new LoginDialog(this, authService, engineLabel);
            dlg.setVisible(true);
            UserRole next = dlg.getAuthenticatedRole();
            if (next != null) {
                dispose();
                new MainFrame(next, engineLabel, authService, posService).setVisible(true);
            }
        });
        right.add(dbBadge);
        right.add(switchBtn);

        header.add(title, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_BOLD);
        tabs.setBackground(Color.WHITE);

        KasirPanel kasirPanel = null;
        DapurPanel dapurPanel = null;
        AntrianPanel antrianPanel = null;
        RekapPanel rekapPanel = null;
        MenuManagePanel menuPanel = null;

        if (role == UserRole.KASIR || role == UserRole.OWNER) {
            kasirPanel = new KasirPanel(posService);
            tabs.addTab("Kasir", kasirPanel);
        }
        if (role == UserRole.DISPLAY || role == UserRole.OWNER) {
            dapurPanel = new DapurPanel(posService);
            antrianPanel = new AntrianPanel(posService);
            tabs.addTab("Tablet Dapur (KDS)", dapurPanel);
            tabs.addTab("Layar Antrean", antrianPanel);
        }
        if (role == UserRole.OWNER) {
            rekapPanel = new RekapPanel(posService);
            menuPanel = new MenuManagePanel(posService);
            tabs.addTab("Rekap Omzet & Riwayat", rekapPanel);
            tabs.addTab("Kelola Menu", menuPanel);
        }

        final KasirPanel kp = kasirPanel;
        final DapurPanel dp = dapurPanel;
        final AntrianPanel ap = antrianPanel;
        final RekapPanel rp = rekapPanel;
        final MenuManagePanel mp = menuPanel;
        tabs.addChangeListener(e -> {
            var sel = tabs.getSelectedComponent();
            if (sel == kp && kp != null) kp.refreshData();
            else if (sel == dp && dp != null) dp.refreshData();
            else if (sel == ap && ap != null) ap.refreshData();
            else if (sel == rp && rp != null) rp.refreshData();
            else if (sel == mp && mp != null) mp.refreshData();
        });

        root.add(header, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);
    }
}
