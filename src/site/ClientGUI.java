package site;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

//GUI klient pro chat aplikaci, je to zbytečný, ale chtěl jsem GUI

public class ClientGUI extends JFrame {
    private static final int WIDTH = 375;
    private static final int HEIGHT = 667;
    private static final int NAVBAR_HEIGHT = 50;
    
    //CardLayout pro přepínání mezi panely
    private CardLayout cardLayout;
    private JPanel mainPanel;

    private MenuPanel menuPanel;
    private ChatPanel chatPanel;
    
    //Sítě
    private String nickname = null;
    private Socket socket = null;
    private PrintWriter out = null;
    private BufferedReader in = null;
    private boolean connected = false;
    private Thread receiverThread = null;
    
    private static final int DEFAULT_PORT = 12345;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");
    
    public ClientGUI() {
        setTitle("Chat Client");
        setSize(WIDTH, HEIGHT);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        setLocationRelativeTo(null);
        
        //CardLayout pro přepínání obrazovek
        cardLayout = new CardLayout();
        mainPanel = new JPanel(cardLayout);

        menuPanel = new MenuPanel();
        chatPanel = new ChatPanel();
        
        mainPanel.add(menuPanel, "MENU");
        mainPanel.add(chatPanel, "CHAT");
        
        add(mainPanel);
        
        //menu jako první
        cardLayout.show(mainPanel, "MENU");
    }
    
    //Menu panel
    class MenuPanel extends JPanel {
        private JTextField nicknameField;
        private JTextField ipField;
        private JButton connectButton;
        
        public MenuPanel() {
            setLayout(new BorderLayout());
            setBackground(new Color(18, 18, 18));

            JPanel navbar = createNavbar();
            add(navbar, BorderLayout.NORTH);

            //Body
            JPanel body = new JPanel();
            body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
            body.setBackground(new Color(18, 18, 18));
            body.setBorder(new EmptyBorder(40, 30, 40, 30));

            //Nadpis
            JLabel titleLabel = new JLabel("Chat Client");
            titleLabel.setFont(new Font("Arial", Font.BOLD, 28));
            titleLabel.setForeground(Color.WHITE);
            titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            body.add(titleLabel);
            body.add(Box.createRigidArea(new Dimension(0, 10)));
            
            JLabel subtitleLabel = new JLabel("Připoj se k serveru");
            subtitleLabel.setFont(new Font("Arial", Font.PLAIN, 14));
            subtitleLabel.setForeground(new Color(150, 150, 150));
            subtitleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            body.add(subtitleLabel);
            body.add(Box.createRigidArea(new Dimension(0, 40)));

            //Nick
            JLabel nickLabel = new JLabel("Tvoje jméno");
            nickLabel.setFont(new Font("Arial", Font.PLAIN, 14));
            nickLabel.setForeground(new Color(200, 200, 200));
            nickLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            body.add(nickLabel);
            body.add(Box.createRigidArea(new Dimension(0, 8)));
            
            nicknameField = createStyledTextField();
            nicknameField.setMaximumSize(new Dimension(300, 40));
            nicknameField.setAlignmentX(Component.CENTER_ALIGNMENT);
            body.add(nicknameField);
            body.add(Box.createRigidArea(new Dimension(0, 25)));

            //ip
            JLabel ipLabel = new JLabel("IP adresa serveru");
            ipLabel.setFont(new Font("Arial", Font.PLAIN, 14));
            ipLabel.setForeground(new Color(200, 200, 200));
            ipLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            body.add(ipLabel);
            body.add(Box.createRigidArea(new Dimension(0, 8)));
            
            ipField = createStyledTextField();
            ipField.setText("127.0.0.1");
            ipField.setMaximumSize(new Dimension(300, 40));
            ipField.setAlignmentX(Component.CENTER_ALIGNMENT);
            body.add(ipField);
            body.add(Box.createRigidArea(new Dimension(0, 35)));
            
            //Connect button
            connectButton = createStyledButton("Připojit");
            connectButton.addActionListener(e -> handleConnect());
            connectButton.setMaximumSize(new Dimension(300, 45));
            connectButton.setAlignmentX(Component.CENTER_ALIGNMENT);
            body.add(connectButton);
            
            add(body, BorderLayout.CENTER);
        }
        
        private JPanel createNavbar() {
            JPanel navbar = new JPanel(new BorderLayout());
            navbar.setBackground(new Color(28, 28, 30));
            navbar.setPreferredSize(new Dimension(WIDTH, NAVBAR_HEIGHT));
            navbar.setBorder(new EmptyBorder(10, 15, 10, 15));
            
            //Exit tlačítko vlevo
            JButton exitBtn = new JButton("X");
            exitBtn.setFont(new Font("Arial", Font.BOLD, 18));
            exitBtn.setForeground(new Color(255, 255, 255));
            exitBtn.setBackground(new Color(28, 28, 30));
            exitBtn.setBorderPainted(false);
            exitBtn.setFocusPainted(false);
            exitBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
            exitBtn.addActionListener(e -> System.exit(0));
            navbar.add(exitBtn, BorderLayout.WEST);
            
            return navbar;
        }
        
        private void handleConnect() {
            String nick = nicknameField.getText().trim();
            String ip = ipField.getText().trim();
            
            //Validace
            if (nick.isEmpty()) {
                JOptionPane.showMessageDialog(this, 
                    "Zadej své jméno!", "Chyba", JOptionPane.ERROR_MESSAGE);
                return;
            }
            if (nick.contains(" ")) {
                JOptionPane.showMessageDialog(this, 
                    "Jméno nesmí obsahovat mezery!", "Chyba", JOptionPane.ERROR_MESSAGE);
                return;
            }
            if (nick.length() > 20) {
                JOptionPane.showMessageDialog(this, 
                    "Jméno musí být max 20 znaků!", "Chyba", JOptionPane.ERROR_MESSAGE);
                return;
            }
            if (ip.isEmpty()) {
                JOptionPane.showMessageDialog(this, 
                    "Zadej IP adresu serveru!", "Chyba", JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            //Pokus o připojení
            connectButton.setEnabled(false);
            connectButton.setText("Připojuji...");
            
            new Thread(() -> {
                if (connectToServer(nick, ip)) {
                    SwingUtilities.invokeLater(() -> {
                        chatPanel.setNickname(nick);
                        cardLayout.show(mainPanel, "CHAT");
                        connectButton.setEnabled(true);
                        connectButton.setText("Připojit");
                    });
                } else {
                    SwingUtilities.invokeLater(() -> {
                        connectButton.setEnabled(true);
                        connectButton.setText("Připojit");
                    });
                }
            }).start();
        }
    }
    
    //Chat panel
    class ChatPanel extends JPanel {
        private JLabel nicknameLabel;
        private JTextPane chatArea;
        private StyledDocument doc;
        private JTextField messageField;
        private JButton sendButton;
        private JScrollPane scrollPane;
        
        public ChatPanel() {
            setLayout(new BorderLayout());
            setBackground(new Color(18, 18, 18));

            JPanel navbar = createChatNavbar();
            add(navbar, BorderLayout.NORTH);
            
            //body
            chatArea = new JTextPane();
            chatArea.setEditable(false);
            chatArea.setBackground(new Color(18, 18, 18));
            chatArea.setForeground(Color.WHITE);
            chatArea.setFont(new Font("Arial", Font.PLAIN, 14));
            chatArea.setBorder(new EmptyBorder(10, 10, 10, 10));
            doc = chatArea.getStyledDocument();
            
            scrollPane = new JScrollPane(chatArea);
            scrollPane.setBorder(null);
            scrollPane.getVerticalScrollBar().setUnitIncrement(16);
            scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
            scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

            scrollPane.getVerticalScrollBar().setBackground(new Color(18, 18, 18));
            scrollPane.getVerticalScrollBar().setUI(new javax.swing.plaf.basic.BasicScrollBarUI() {
                @Override
                protected void configureScrollBarColors() {
                    this.thumbColor = new Color(60, 60, 60);
                    this.trackColor = new Color(18, 18, 18);
                }
                @Override
                protected JButton createDecreaseButton(int orientation) {
                    JButton button = new JButton();
                    button.setPreferredSize(new Dimension(0, 0));
                    return button;
                }
                @Override
                protected JButton createIncreaseButton(int orientation) {
                    JButton button = new JButton();
                    button.setPreferredSize(new Dimension(0, 0));
                    return button;
                }
            });
            add(scrollPane, BorderLayout.CENTER);
            
            //Bottom panel
            JPanel bottomPanel = new JPanel(new BorderLayout());
            bottomPanel.setBackground(new Color(28, 28, 30));
            bottomPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
            
            messageField = createStyledTextField();
            messageField.setPreferredSize(new Dimension(0, 40));
            messageField.addActionListener(e -> sendMessage());
            bottomPanel.add(messageField, BorderLayout.CENTER);
            
            sendButton = new JButton("➤");
            sendButton.setFont(new Font("Arial", Font.BOLD, 18));
            sendButton.setForeground(Color.WHITE);
            sendButton.setBackground(new Color(0, 122, 255));
            sendButton.setBorderPainted(false);
            sendButton.setFocusPainted(false);
            sendButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
            sendButton.setPreferredSize(new Dimension(50, 40));
            sendButton.addActionListener(e -> sendMessage());
            bottomPanel.add(sendButton, BorderLayout.EAST);
            
            add(bottomPanel, BorderLayout.SOUTH);
        }
        
        private JPanel createChatNavbar() {
            JPanel navbar = new JPanel(new BorderLayout());
            navbar.setBackground(new Color(28, 28, 30));
            navbar.setPreferredSize(new Dimension(WIDTH, NAVBAR_HEIGHT));
            navbar.setBorder(new EmptyBorder(10, 15, 10, 15));
            
            //Back tlačítko
            JButton backBtn = new JButton("<");
            backBtn.setFont(new Font("Arial", Font.BOLD, 20));
            backBtn.setForeground(new Color(0, 122, 255)); //modrá jako iOS
            backBtn.setBackground(new Color(28, 28, 30));
            backBtn.setBorderPainted(false);
            backBtn.setFocusPainted(false);
            backBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
            backBtn.addActionListener(e -> handleBack());
            navbar.add(backBtn, BorderLayout.WEST);
            
            //Nick
            nicknameLabel = new JLabel();
            nicknameLabel.setFont(new Font("Arial", Font.BOLD, 16));
            nicknameLabel.setForeground(Color.WHITE);
            navbar.add(nicknameLabel, BorderLayout.CENTER);
            
            return navbar;
        }
        
        public void setNickname(String nick) {
            nicknameLabel.setText(nick);
        }
        
        public void appendMessage(String message, boolean isOwn, boolean isSystem) {
            SwingUtilities.invokeLater(() -> {
                try {
                    //Styly
                    SimpleAttributeSet attrs = new SimpleAttributeSet();
                    
                    if (isSystem) {
                        //Systémová zpráva - centrována, šedá
                        StyleConstants.setForeground(attrs, new Color(150, 150, 150));
                        StyleConstants.setItalic(attrs, true);
                        StyleConstants.setAlignment(attrs, StyleConstants.ALIGN_CENTER);
                        doc.setParagraphAttributes(doc.getLength(), 1, attrs, false);
                        doc.insertString(doc.getLength(), message + "\n\n", attrs);
                    } else if (isOwn) {
                        //Vlastní zpráva -> vpravo, modrá
                        StyleConstants.setForeground(attrs, new Color(0, 122, 255));
                        StyleConstants.setAlignment(attrs, StyleConstants.ALIGN_RIGHT);
                        doc.setParagraphAttributes(doc.getLength(), 1, attrs, false);
                        doc.insertString(doc.getLength(), message + "\n", attrs);
                    } else {
                        //Cizí zpráva -> vlevo, bílá
                        StyleConstants.setForeground(attrs, Color.WHITE);
                        StyleConstants.setAlignment(attrs, StyleConstants.ALIGN_LEFT);
                        doc.setParagraphAttributes(doc.getLength(), 1, attrs, false);
                        doc.insertString(doc.getLength(), message + "\n", attrs);
                    }
                    
                    //Scroll dolů
                    chatArea.setCaretPosition(doc.getLength());
                } catch (BadLocationException e) {
                    e.printStackTrace();
                }
            });
        }
        
        public void clearChat() {
            SwingUtilities.invokeLater(() -> {
                try {
                    doc.remove(0, doc.getLength());
                } catch (BadLocationException e) {
                    e.printStackTrace();
                }
            });
        }
        
        private void sendMessage() {
            String message = messageField.getText().trim();
            if (message.isEmpty() || out == null || !connected) {
                return;
            }
            
            //Pošli na server
            out.println(message);
            
            //Zobrazí vlastní zprávu
            String timestamp = "[" + LocalTime.now().format(TIME_FORMATTER) + "]";
            appendMessage(timestamp + " Já: " + message, true, false);
            
            messageField.setText("");
        }
        
        private void handleBack() {
            int result = JOptionPane.showConfirmDialog(this,
                "Opravdu se chceš odpojit?",
                "Odpojení",
                JOptionPane.YES_NO_OPTION);
            
            if (result == JOptionPane.YES_OPTION) {
                disconnectFromServer();
                clearChat();
                cardLayout.show(mainPanel, "MENU");
            }
        }
    }
    
    //síťová logika
    
    private boolean connectToServer(String nick, String host) {
        try {
            socket = new Socket(host, DEFAULT_PORT);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            
            //pošle nick
            out.println("NICK:" + nick);
            nickname = nick;
            connected = true;
            
            //Spusť vlákno pro příjem zpráv
            receiverThread = new Thread(new MessageReceiver());
            receiverThread.setDaemon(true);
            receiverThread.start();
            
            return true;
            
        } catch (IOException e) {
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(this,
                    "Nepodařilo se připojit k serveru!\n" + e.getMessage(),
                    "Chyba připojení",
                    JOptionPane.ERROR_MESSAGE);
            });
            return false;
        }
    }
    
    private void disconnectFromServer() {
        connected = false;
        
        if (out != null) {
            out.println("QUIT");
        }
        
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        
        socket = null;
        out = null;
        in = null;
    }
    
    //Vlákno pro příjem zpráv
    class MessageReceiver implements Runnable {
        @Override
        public void run() {
            try {
                String message;
                while (connected && (message = in.readLine()) != null) {
                    String msg = message;
                    
                    //Rozpoznej typ zprávy
                    if (msg.contains("----")) {
                        //Systémová zpráva
                        chatPanel.appendMessage(msg, false, true);
                    } else {
                        //Normální zpráva od ostatních
                        chatPanel.appendMessage(msg, false, false);
                    }
                }
            } catch (IOException e) {
                if (connected) {
                    SwingUtilities.invokeLater(() -> {
                        JOptionPane.showMessageDialog(ClientGUI.this,
                            "Spojení se serverem bylo ztraceno!",
                            "Chyba",
                            JOptionPane.ERROR_MESSAGE);
                        chatPanel.clearChat();
                        cardLayout.show(mainPanel, "MENU");
                    });
                    connected = false;
                }
            }
        }
    }
    
    //Metody pro style, pomocné
    
    private JTextField createStyledTextField() {
        JTextField field = new JTextField();
        field.setFont(new Font("Arial", Font.PLAIN, 15));
        field.setBackground(new Color(44, 44, 46));
        field.setForeground(Color.WHITE);
        field.setCaretColor(Color.WHITE);
        field.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(58, 58, 60), 1),
            BorderFactory.createEmptyBorder(8, 12, 8, 12)
        ));
        return field;
    }
    
    private JButton createStyledButton(String text) {
        JButton button = new JButton(text);
        button.setFont(new Font("Arial", Font.BOLD, 15));
        button.setForeground(Color.WHITE);
        button.setBackground(new Color(0, 122, 255));
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        
        //Hover effect
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.setBackground(new Color(10, 132, 255));
            }
            
            @Override
            public void mouseExited(MouseEvent e) {
                button.setBackground(new Color(0, 122, 255));
            }
        });
        
        return button;
    }

    //main
    public static void main(String[] args) {
        //Nastaví look and feel
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        SwingUtilities.invokeLater(() -> {
            ClientGUI gui = new ClientGUI();
            gui.setVisible(true);
        });
    }
}


