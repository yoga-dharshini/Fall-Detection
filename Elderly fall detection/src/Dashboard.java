import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

public class Dashboard extends JFrame {

    // ==========================================
    // GMAIL CONFIGURATION
    // ==========================================

    static final String GMAIL_USERNAME =
            System.getenv("DASHBOARD_GMAIL");

    static final String GMAIL_APP_PASSWORD =
            System.getenv("DASHBOARD_APP_PASSWORD");

    static final String ALERT_TO =
            "yogadharshini2328@gmail.com";

    // ==========================================
    // SYSTEM CONFIGURATION
    // ==========================================

    static final int PORT = 8080;

    static final long EMAIL_COOLDOWN = 30_000;

    // ==========================================
    // LIGHT BURGUNDY THEME
    // ==========================================

    private static final Color BACKGROUND =
            new Color(251, 247, 244);

    private static final Color PANEL =
            new Color(244, 233, 229);

    private static final Color CARD =
            new Color(255, 255, 255);

    private static final Color CARD_LIGHT =
            new Color(248, 239, 237);

    private static final Color BURGUNDY =
            new Color(100, 30, 43);

    private static final Color DARK_WINE =
            new Color(43, 32, 34);

    private static final Color ROSE =
            new Color(217, 166, 166);

    private static final Color PALE_ROSE =
            new Color(250, 237, 235);

    private static final Color TEXT =
            new Color(62, 43, 45);

    private static final Color MUTED =
            new Color(128, 109, 109);

    private static final Color BORDER =
            new Color(229, 210, 208);

    private static final Color RED =
            new Color(190, 38, 45);

    private static final Color PALE_RED =
            new Color(252, 232, 232);

    // ==========================================
    // DASHBOARD COMPONENTS
    // ==========================================

    private JLabel statusLabel;
    private JLabel accelerationLabel;
    private JLabel deviceLabel;
    private JLabel emailLabel;
    private JLabel timeLabel;

    private JLabel fallCountLabel;
    private JLabel emailCountLabel;

    private JTextArea historyArea;

    private JPanel statusCard;

    private JButton testButton;
    private JButton acknowledgeButton;

    private volatile long lastSeen = 0;
    private volatile long lastEmail = 0;

    private volatile boolean alarm = false;
    private volatile boolean emailInProgress = false;

    private int totalFalls = 0;
    private int totalEmails = 0;

    // ==========================================
    // CONSTRUCTOR
    // ==========================================

    public Dashboard() {

        super("FALLGUARD | Smart Fall Detection");

        setDefaultCloseOperation(EXIT_ON_CLOSE);

        setSize(1050, 740);

        setMinimumSize(new Dimension(850, 650));

        getContentPane().setBackground(BACKGROUND);

        setLayout(new BorderLayout(12, 12));

        add(createHeader(), BorderLayout.NORTH);

        add(createMainContent(), BorderLayout.CENTER);

        add(createFooter(), BorderLayout.SOUTH);

        setNormalStatus();

        deviceLabel.setText("WAITING FOR DEVICE");

        emailLabel.setText("GMAIL READY");

        new javax.swing.Timer(1000, e -> {

            updateClock();

            checkDeviceConnection();

        }).start();

        updateClock();

        setLocationRelativeTo(null);

        setVisible(true);

        startServer();

        log("FallGuard dashboard initialized");

    }

    // ==========================================
    // HEADER
    // ==========================================

    private JPanel createHeader() {

        JPanel header = new JPanel(new BorderLayout());

        header.setBackground(BURGUNDY);

        header.setBorder(
                new EmptyBorder(22, 28, 22, 28));

        JPanel titlePanel = new JPanel();

        titlePanel.setLayout(
                new BoxLayout(titlePanel, BoxLayout.Y_AXIS));

        titlePanel.setBackground(BURGUNDY);

        JLabel title = new JLabel("FALLGUARD");

        title.setFont(
                new Font("SansSerif", Font.BOLD, 32));

        title.setForeground(Color.WHITE);

        JLabel subtitle = new JLabel(
                "SMART FALL DETECTION & EMERGENCY MONITORING");

        subtitle.setFont(
                new Font("SansSerif", Font.PLAIN, 11));

        subtitle.setForeground(new Color(245, 220, 220));

        subtitle.setBorder(
                new EmptyBorder(5, 2, 0, 0));

        titlePanel.add(title);

        titlePanel.add(subtitle);

        timeLabel = new JLabel();

        timeLabel.setFont(
                new Font("Monospaced", Font.BOLD, 16));

        timeLabel.setForeground(Color.WHITE);

        timeLabel.setHorizontalAlignment(
                SwingConstants.RIGHT);

        header.add(titlePanel, BorderLayout.WEST);

        header.add(timeLabel, BorderLayout.EAST);

        return header;
    }

    // ==========================================
    // MAIN CONTENT
    // ==========================================

    private JPanel createMainContent() {

        JPanel main = new JPanel(new BorderLayout(15, 15));

        main.setBackground(BACKGROUND);

        main.setBorder(
                new EmptyBorder(8, 25, 8, 25));

        JPanel topCards = new JPanel(
                new GridLayout(1, 3, 15, 15));

        topCards.setBackground(BACKGROUND);

        topCards.add(createDeviceCard());

        topCards.add(createAccelerationCard());

        topCards.add(createEmailCard());

        statusCard = createStatusCard();

        JPanel statistics = createStatisticsPanel();

        JPanel history = createHistoryPanel();

        JPanel lowerPanel = new JPanel(new BorderLayout(15, 15));

        lowerPanel.setBackground(BACKGROUND);

        lowerPanel.add(statistics, BorderLayout.WEST);

        lowerPanel.add(history, BorderLayout.CENTER);

        JPanel content = new JPanel(new BorderLayout(15, 15));

        content.setBackground(BACKGROUND);

        content.add(topCards, BorderLayout.NORTH);

        content.add(statusCard, BorderLayout.CENTER);

        content.add(lowerPanel, BorderLayout.SOUTH);

        main.add(content, BorderLayout.CENTER);

        return main;
    }

    // ==========================================
    // DEVICE CARD
    // ==========================================

    private JPanel createDeviceCard() {

        JPanel card = createCard();

        card.setLayout(
                new BoxLayout(card, BoxLayout.Y_AXIS));

        card.add(createSmallTitle("DEVICE CONNECTION"));

        card.add(Box.createVerticalStrut(15));

        deviceLabel = new JLabel("WAITING");

        deviceLabel.setFont(
                new Font("SansSerif", Font.BOLD, 19));

        deviceLabel.setForeground(BURGUNDY);

        card.add(deviceLabel);

        card.add(Box.createVerticalStrut(8));

        JLabel info = new JLabel("ESP32 / MPU6050");

        info.setForeground(MUTED);

        info.setFont(
                new Font("SansSerif", Font.PLAIN, 12));

        card.add(info);

        return card;
    }

    // ==========================================
    // ACCELERATION CARD
    // ==========================================

    private JPanel createAccelerationCard() {

        JPanel card = createCard();

        card.setLayout(
                new BoxLayout(card, BoxLayout.Y_AXIS));

        card.add(createSmallTitle("LIVE ACCELERATION"));

        card.add(Box.createVerticalStrut(8));

        accelerationLabel = new JLabel("-- g");

        accelerationLabel.setFont(
                new Font("SansSerif", Font.BOLD, 34));

        accelerationLabel.setForeground(BURGUNDY);

        card.add(accelerationLabel);

        JLabel info = new JLabel("MPU6050 SENSOR READING");

        info.setForeground(MUTED);

        info.setFont(
                new Font("SansSerif", Font.PLAIN, 11));

        card.add(info);

        return card;
    }

    // ==========================================
    // EMAIL CARD
    // ==========================================

    private JPanel createEmailCard() {

        JPanel card = createCard();

        card.setLayout(
                new BoxLayout(card, BoxLayout.Y_AXIS));

        card.add(createSmallTitle("EMAIL NOTIFICATION"));

        card.add(Box.createVerticalStrut(15));

        emailLabel = new JLabel("GMAIL READY");

        emailLabel.setFont(
                new Font("SansSerif", Font.BOLD, 18));

        emailLabel.setForeground(BURGUNDY);

        card.add(emailLabel);

        card.add(Box.createVerticalStrut(8));

        JLabel info = new JLabel("GMAIL SMTP SERVICE");

        info.setForeground(MUTED);

        info.setFont(
                new Font("SansSerif", Font.PLAIN, 11));

        card.add(info);

        return card;
    }

    // ==========================================
    // MAIN STATUS CARD
    // ==========================================

    private JPanel createStatusCard() {

        JPanel card = createCard();

        card.setLayout(
                new BoxLayout(card, BoxLayout.Y_AXIS));

        card.setBackground(PALE_ROSE);

        card.setBorder(
                new CompoundBorder(
                        new LineBorder(ROSE, 1, true),
                        new EmptyBorder(25, 20, 25, 20)));

        JLabel heading = new JLabel(
                "CURRENT MONITORING STATUS");

        heading.setFont(
                new Font("SansSerif", Font.BOLD, 13));

        heading.setForeground(BURGUNDY);

        heading.setAlignmentX(Component.CENTER_ALIGNMENT);

        statusLabel = new JLabel("NO FALL DETECTED");

        statusLabel.setFont(
                new Font("SansSerif", Font.BOLD, 31));

        statusLabel.setForeground(BURGUNDY);

        statusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel description = new JLabel(
                "Continuous monitoring is active");

        description.setFont(
                new Font("SansSerif", Font.PLAIN, 13));

        description.setForeground(MUTED);

        description.setAlignmentX(Component.CENTER_ALIGNMENT);

        card.add(Box.createVerticalGlue());

        card.add(heading);

        card.add(Box.createVerticalStrut(20));

        card.add(statusLabel);

        card.add(Box.createVerticalStrut(12));

        card.add(description);

        card.add(Box.createVerticalGlue());

        return card;
    }

    // ==========================================
    // STATISTICS PANEL
    // ==========================================

    private JPanel createStatisticsPanel() {

        JPanel panel = createCard();

        panel.setLayout(
                new BoxLayout(panel, BoxLayout.Y_AXIS));

        panel.setPreferredSize(
                new Dimension(235, 155));

        JLabel title = createSmallTitle(
                "SESSION STATISTICS");

        fallCountLabel = new JLabel("00");

        fallCountLabel.setFont(
                new Font("SansSerif", Font.BOLD, 27));

        fallCountLabel.setForeground(BURGUNDY);

        emailCountLabel = new JLabel("00");

        emailCountLabel.setFont(
                new Font("SansSerif", Font.BOLD, 27));

        emailCountLabel.setForeground(BURGUNDY);

        panel.add(title);

        panel.add(Box.createVerticalStrut(12));

        panel.add(createStatisticRow(
                "Total Falls", fallCountLabel));

        panel.add(Box.createVerticalStrut(8));

        panel.add(createStatisticRow(
                "Emails Sent", emailCountLabel));

        return panel;
    }

    private JPanel createStatisticRow(
            String name, JLabel value) {

        JPanel row = new JPanel(new BorderLayout());

        row.setBackground(CARD);

        JLabel label = new JLabel(name);

        label.setForeground(TEXT);

        label.setFont(
                new Font("SansSerif", Font.PLAIN, 13));

        row.add(label, BorderLayout.WEST);

        row.add(value, BorderLayout.EAST);

        return row;
    }

    // ==========================================
    // ACTIVITY HISTORY
    // ==========================================

    private JPanel createHistoryPanel() {

        JPanel panel = createCard();

        panel.setLayout(new BorderLayout(5, 10));

        JLabel heading = createSmallTitle(
                "RECENT ACTIVITY HISTORY");

        historyArea = new JTextArea();

        historyArea.setEditable(false);

        historyArea.setLineWrap(true);

        historyArea.setWrapStyleWord(true);

        historyArea.setBackground(CARD_LIGHT);

        historyArea.setForeground(TEXT);

        historyArea.setCaretColor(BURGUNDY);

        historyArea.setFont(
                new Font("Monospaced", Font.PLAIN, 12));

        historyArea.setBorder(
                new EmptyBorder(8, 8, 8, 8));

        JScrollPane scroll = new JScrollPane(historyArea);

        scroll.setBorder(
                new LineBorder(BORDER));

        scroll.getViewport().setBackground(CARD_LIGHT);

        panel.add(heading, BorderLayout.NORTH);

        panel.add(scroll, BorderLayout.CENTER);

        return panel;
    }

    // ==========================================
    // FOOTER BUTTONS
    // ==========================================

    private JPanel createFooter() {

        JPanel footer = new JPanel(
                new FlowLayout(FlowLayout.CENTER, 15, 15));

        footer.setBackground(BACKGROUND);

        footer.setBorder(
                new EmptyBorder(0, 15, 15, 15));

        acknowledgeButton = new JButton(
                "ACKNOWLEDGE / CLEAR");

        styleButton(acknowledgeButton, false);

        acknowledgeButton.addActionListener(e ->
                clearAlarm("Alarm acknowledged from dashboard"));

        testButton = new JButton("SEND TEST EMAIL");

        styleButton(testButton, true);

        testButton.addActionListener(e -> {

            sendEmail(
                    "Fall Detector Test Email",

                    "This is a test email from your "
                    + "MPU6050 Fall Detection System.\n\n"
                    + "Gmail email notification is working."
            );

        });

        footer.add(acknowledgeButton);

        footer.add(testButton);

        return footer;
    }

    // ==========================================
    // REUSABLE DESIGN FUNCTIONS
    // ==========================================

    private JPanel createCard() {

        JPanel card = new JPanel();

        card.setBackground(CARD);

        card.setBorder(
                new CompoundBorder(
                        new LineBorder(BORDER, 1, true),
                        new EmptyBorder(18, 18, 18, 18)));

        return card;
    }

    private JLabel createSmallTitle(String text) {

        JLabel label = new JLabel(text);

        label.setFont(
                new Font("SansSerif", Font.BOLD, 11));

        label.setForeground(BURGUNDY);

        return label;
    }

    private void styleButton(
            JButton button, boolean primary) {

        button.setFont(
                new Font("SansSerif", Font.BOLD, 12));

        button.setForeground(
                primary ? Color.WHITE : BURGUNDY);

        button.setBackground(
                primary ? BURGUNDY : PALE_ROSE);

        button.setFocusPainted(false);

        button.setOpaque(true);

        button.setBorder(
                new CompoundBorder(
                        new LineBorder(
                                primary ? BURGUNDY : ROSE,
                                1, true),
                        new EmptyBorder(12, 22, 12, 22)));

        button.setCursor(
                new Cursor(Cursor.HAND_CURSOR));
    }

    // ==========================================
    // HTTP SERVER
    // ==========================================

    private void startServer() {

        try {

            HttpServer server = HttpServer.create(
                    new InetSocketAddress(PORT), 0);

            // STATUS ENDPOINT

            server.createContext("/status", ex -> {

                lastSeen = System.currentTimeMillis();

                String g = param(ex, "g");

                boolean a = "1".equals(
                        param(ex, "alarm"));

                SwingUtilities.invokeLater(() -> {

                    accelerationLabel.setText(
                            g.isEmpty() ? "-- g" : g + " g");

                    if (!alarm && !a) {

                        setNormalStatus();
                    }
                });

                reply(ex);
            });

            // FALL ENDPOINT

            server.createContext("/fall", ex -> {

                lastSeen = System.currentTimeMillis();

                String g = param(ex, "g");

                SwingUtilities.invokeLater(() -> onFall(g));

                reply(ex);
            });

            // CANCEL ENDPOINT

            server.createContext("/cancel", ex -> {

                lastSeen = System.currentTimeMillis();

                SwingUtilities.invokeLater(() ->
                        clearAlarm(
                                "Alarm stopped with device button"));

                reply(ex);
            });

            server.setExecutor(
                    Executors.newCachedThreadPool());

            server.start();

            log("HTTP server started on port " + PORT);

        } catch (IOException e) {

            log("SERVER ERROR: " + e.getMessage());
        }
    }

    // ==========================================
    // FALL DETECTION
    // ==========================================

    private void onFall(String g) {

        boolean newFall = !alarm;

        alarm = true;

        statusLabel.setText("FALL DETECTED!");

        statusLabel.setForeground(RED);

        statusCard.setBackground(PALE_RED);

        statusCard.setBorder(
                new CompoundBorder(
                        new LineBorder(RED, 2, true),
                        new EmptyBorder(25, 20, 25, 20)));

        log("EMERGENCY: FALL DETECTED | " + g + " g");

        if (newFall) {

            totalFalls++;

            fallCountLabel.setText(
                    String.format("%02d", totalFalls));
        }

        long now = System.currentTimeMillis();

        if (!emailInProgress
                && now - lastEmail >= EMAIL_COOLDOWN) {

            String time = LocalDateTime.now().format(
                    DateTimeFormatter.ofPattern(
                            "dd-MM-yyyy HH:mm:ss"));

            String subject =
                    "EMERGENCY ALERT - FALL DETECTED!";

            String body =
                    "EMERGENCY ALERT!\n\n"

                    + "A fall has been detected by the "
                    + "MPU6050 sensor.\n\n"

                    + "FALL DETAILS\n"
                    + "----------------------------\n"

                    + "Status: FALL DETECTED\n"

                    + "Acceleration: " + g + " g\n"

                    + "Detection Time: " + time + "\n"

                    + "Device: ESP32 + MPU6050\n"

                    + "System: FallGuard Dashboard\n"

                    + "----------------------------\n\n"

                    + "Please check the person's condition "
                    + "immediately.\n\n"

                    + "This is an automatic emergency alert.";

            sendEmail(subject, body, true);

        } else {

            log("EMAIL SKIPPED - COOLDOWN OR EMAIL ACTIVE");
        }
    }

    // ==========================================
    // GMAIL SMTP
    // ==========================================

    private void sendEmail(
            String subject, String body) {

        sendEmail(subject, body, false);
    }

    private void sendEmail(
            String subject,
            String body,
            boolean emergencyEmail) {

        if (emailInProgress) {

            log("EMAIL SKIPPED - ANOTHER EMAIL IS SENDING");

            return;
        }

        emailInProgress = true;

        emailLabel.setText("SENDING...");

        emailLabel.setForeground(BURGUNDY);

        CompletableFuture.runAsync(() -> {

            try {

                if (GMAIL_USERNAME == null
                        || GMAIL_APP_PASSWORD == null
                        || GMAIL_USERNAME.isBlank()
                        || GMAIL_APP_PASSWORD.isBlank()) {

                    throw new IllegalStateException(
                            "Gmail credentials are missing");
                }

                Properties properties = new Properties();

                properties.put(
                        "mail.smtp.auth", "true");

                properties.put(
                        "mail.smtp.starttls.enable", "true");

                properties.put(
                        "mail.smtp.host", "smtp.gmail.com");

                properties.put(
                        "mail.smtp.port", "587");

                properties.put(
                        "mail.smtp.connectiontimeout", "10000");

                properties.put(
                        "mail.smtp.timeout", "10000");

                properties.put(
                        "mail.smtp.writetimeout", "10000");

                Session session = Session.getInstance(
                        properties,
                        new Authenticator() {

                            @Override
                            protected PasswordAuthentication
                            getPasswordAuthentication() {

                                return new PasswordAuthentication(
                                        GMAIL_USERNAME,
                                        GMAIL_APP_PASSWORD);
                            }
                        });

                Message message = new MimeMessage(session);

                message.setFrom(
                        new InternetAddress(GMAIL_USERNAME));

                message.setRecipients(
                        Message.RecipientType.TO,
                        InternetAddress.parse(ALERT_TO));

                message.setSubject(subject);

                message.setText(body);

                Transport.send(message);

                SwingUtilities.invokeLater(() -> {

                    totalEmails++;

                    emailCountLabel.setText(
                            String.format("%02d", totalEmails));

                    emailLabel.setText("EMAIL SENT");

                    emailLabel.setForeground(BURGUNDY);

                    // Cooldown starts only after successful delivery.
                    if (emergencyEmail) {

                        lastEmail = System.currentTimeMillis();
                    }

                    emailInProgress = false;

                    log("EMAIL SENT SUCCESSFULLY TO "
                            + ALERT_TO);
                });

            } catch (Exception e) {

                SwingUtilities.invokeLater(() -> {

                    emailLabel.setText("EMAIL FAILED");

                    emailLabel.setForeground(RED);

                    emailInProgress = false;

                    log("EMAIL FAILED: " + e.getMessage());
                });
            }

        });
    }

    // ==========================================
    // CLEAR ALARM
    // ==========================================

    private void clearAlarm(String reason) {

        alarm = false;

        setNormalStatus();

        log(reason);
    }

    // ==========================================
    // NORMAL STATUS
    // ==========================================

    private void setNormalStatus() {

        statusLabel.setText("NO FALL DETECTED");

        statusLabel.setForeground(BURGUNDY);

        statusCard.setBackground(PALE_ROSE);

        statusCard.setBorder(
                new CompoundBorder(
                        new LineBorder(ROSE, 1, true),
                        new EmptyBorder(25, 20, 25, 20)));
    }

    // ==========================================
    // DEVICE CONNECTION
    // ==========================================

    private void checkDeviceConnection() {

        if (lastSeen == 0) {

            return;
        }

        long difference =
                System.currentTimeMillis() - lastSeen;

        if (difference > 5000) {

            deviceLabel.setText("ESP32 OFFLINE");

            deviceLabel.setForeground(RED);

        } else {

            deviceLabel.setText("ESP32 ONLINE");

            deviceLabel.setForeground(BURGUNDY);
        }
    }

    // ==========================================
    // CLOCK
    // ==========================================

    private void updateClock() {

        String time = LocalDateTime.now().format(
                DateTimeFormatter.ofPattern(
                        "dd MMM yyyy  |  HH:mm:ss"));

        timeLabel.setText(time);
    }

    // ==========================================
    // ACTIVITY LOG
    // ==========================================

    private void log(String message) {

        String time = LocalTime.now().format(
                DateTimeFormatter.ofPattern("HH:mm:ss"));

        String entry = "[" + time + "] "
                + message + "\n";

        SwingUtilities.invokeLater(() -> {

            historyArea.append(entry);

            historyArea.setCaretPosition(
                    historyArea.getDocument().getLength());
        });
    }

    // ==========================================
    // HTTP PARAMETER
    // ==========================================

    private static String param(
            HttpExchange ex, String key) {

        String query = ex.getRequestURI().getRawQuery();

        if (query == null) {

            return "";
        }

        for (String pair : query.split("&")) {

            String[] kv = pair.split("=", 2);

            if (kv.length == 2
                    && kv[0].equals(key)) {

                return URLDecoder.decode(
                        kv[1],
                        StandardCharsets.UTF_8);
            }
        }

        return "";
    }

    // ==========================================
    // HTTP RESPONSE
    // ==========================================

    private static void reply(
            HttpExchange ex) throws IOException {

        byte[] b = "OK".getBytes(
                StandardCharsets.UTF_8);

        ex.sendResponseHeaders(200, b.length);

        try (OutputStream os = ex.getResponseBody()) {

            os.write(b);
        }
    }

    // ==========================================
    // MAIN METHOD
    // ==========================================

    public static void main(String[] args) {

        SwingUtilities.invokeLater(
                Dashboard::new);
    }
}