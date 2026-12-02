package view;

import storage.ClientDataStore;
import auth.AuthClient;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;

/**
 * 로그인과 회원가입 화면.
 * 입력 폼은 별도의 고정 폭 컨테이너에 넣고 GridBagLayout으로 중앙 정렬한다.
 */
public final class LoginDialog {
    private LoginDialog() {}
    private static ClientDataStore.Account result;

    private static final Color NAVY = new Color(22, 42, 74);
    private static final Color BLUE = new Color(35, 105, 220);
    private static final Color BLUE_DARK = new Color(25, 82, 185);
    private static final Color TEXT = new Color(35, 45, 62);
    private static final Color MUTED = new Color(105, 119, 140);
    private static final Color BORDER = new Color(218, 226, 238);
    private static final Color BACKGROUND = new Color(243, 246, 251);
    private static final Font NORMAL = new Font("맑은 고딕", Font.PLAIN, 14);
    private static final Font BOLD = new Font("맑은 고딕", Font.BOLD, 14);
    private static final int FORM_WIDTH = 360;

    public static ClientDataStore.Account show() {
        result = null;

        final boolean firstAccount;
        try {
            firstAccount = !AuthClient.hasAccounts();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(null, "데이터베이스 확인 실패: " + ex.getMessage(),
                    "SmartAcademic", JOptionPane.ERROR_MESSAGE);
            return null;
        }

        JDialog dialog = new JDialog((Frame) null, "SmartAcademic", true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setSize(620, 740);
        dialog.setMinimumSize(new Dimension(580, 700));
        dialog.setResizable(false);

        CardLayout cardLayout = new CardLayout();
        JPanel cards = new JPanel(cardLayout);
        cards.setOpaque(false);

        JTextField loginName = new JTextField();
        JPasswordField loginPass = new JPasswordField();
        JTextField signupName = new JTextField();
        JPasswordField signupPass = new JPasswordField();
        JPasswordField confirmPass = new JPasswordField();

        JPanel loginCard = createCard();
        JPanel loginForm = createFormPanel();
        addBrand(loginForm, 0);
        addHeading(loginForm, 1, "다시 만나서 반가워!", "계정에 로그인하고 학업 관리를 시작해.");
        addField(loginForm, 2, "아이디", loginName, "아이디를 입력해");
        addField(loginForm, 3, "비밀번호", loginPass, "비밀번호를 입력해");

        JButton loginButton = primaryButton("로그인");
        addFullWidth(loginForm, loginButton, 4, 12, 0);
        loginButton.addActionListener(e -> {
            char[] pw = loginPass.getPassword();
            try {
                ClientDataStore.Account account = AuthClient.authenticate(loginName.getText().trim(), pw);
                if (account == null) {
                    JOptionPane.showMessageDialog(dialog, "아이디 또는 비밀번호가 올바르지 않아.",
                            "로그인 실패", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                result = account;
                dialog.dispose();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, "로그인 서버에 연결할 수 없어. 서버가 실행 중인지 확인해줘.\n" + ex.getMessage(),
                        "오류", JOptionPane.ERROR_MESSAGE);
            } finally {
                Arrays.fill(pw, '\0');
                loginPass.setText("");
            }
        });

        JLabel signupLink = accountLinkLabel("아직 계정이 없나요? ", "회원가입");
        addFullWidth(loginForm, signupLink, 5, 22, 0);
        signupLink.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                cardLayout.show(cards, "signup");
                dialog.getRootPane().setDefaultButton(null);
            }
        });
        if (firstAccount) {
            addFullWidth(loginForm, smallNote("첫 번째 가입 계정은 관리자 계정으로 생성돼."), 6, 15, 0);
        }
        loginCard.add(loginForm, BorderLayout.CENTER);

        JPanel signupCard = createCard();
        JPanel signupForm = createFormPanel();
        addBrand(signupForm, 0);
        addHeading(signupForm, 1, "회원가입",
                firstAccount ? "첫 계정은 관리자 계정으로 생성돼."
                        : "SmartAcademic 계정을 만들어 학업을 관리해.");
        addField(signupForm, 2, "아이디", signupName,
                "영문 소문자, 숫자, 마침표, 밑줄, 하이픈 사용");
        addField(signupForm, 3, "비밀번호", signupPass, "12자 이상 입력해");
        addField(signupForm, 4, "비밀번호 확인", confirmPass, "비밀번호를 다시 입력해");

        JButton signupButton = primaryButton(firstAccount ? "관리자 계정 만들기" : "회원가입");
        addFullWidth(signupForm, signupButton, 5, 12, 0);
        signupButton.addActionListener(e -> {
            char[] pw = signupPass.getPassword();
            char[] pw2 = confirmPass.getPassword();
            try {
                if (!Arrays.equals(pw, pw2)) {
                    JOptionPane.showMessageDialog(dialog, "비밀번호가 일치하지 않아.",
                            "회원가입 확인", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                AuthClient.register(signupName.getText().trim(), pw,
                        firstAccount ? "ADMIN" : "USER", null);
                JOptionPane.showMessageDialog(dialog,
                        "회원가입이 완료됐어. 로그인 화면에서 로그인해줘.",
                        "가입 완료", JOptionPane.INFORMATION_MESSAGE);
                loginName.setText(signupName.getText().trim());
                signupName.setText("");
                cardLayout.show(cards, "login");
                dialog.getRootPane().setDefaultButton(loginButton);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, "회원가입 실패: " + ex.getMessage(),
                        "회원가입 오류", JOptionPane.ERROR_MESSAGE);
            } finally {
                Arrays.fill(pw, '\0');
                Arrays.fill(pw2, '\0');
                signupPass.setText("");
                confirmPass.setText("");
            }
        });

        JLabel backLink = accountLinkLabel("이미 계정이 있나요? ", "로그인으로 돌아가기");
        addFullWidth(signupForm, backLink, 6, 22, 0);
        backLink.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                cardLayout.show(cards, "login");
                dialog.getRootPane().setDefaultButton(loginButton);
            }
        });
        signupCard.add(signupForm, BorderLayout.CENTER);

        cards.add(loginCard, "login");
        cards.add(signupCard, "signup");

        JPanel background = new JPanel(new GridBagLayout());
        background.setBackground(BACKGROUND);
        background.setBorder(new EmptyBorder(20, 20, 20, 20));
        GridBagConstraints cardConstraints = new GridBagConstraints();
        cardConstraints.gridx = 0;
        cardConstraints.gridy = 0;
        cardConstraints.anchor = GridBagConstraints.CENTER;
        cardConstraints.fill = GridBagConstraints.NONE;
        background.add(cards, cardConstraints);

        dialog.setContentPane(background);
        cardLayout.show(cards, "login");
        dialog.getRootPane().setDefaultButton(loginButton);
        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);
        return result;
    }

    private static JPanel createCard() {
        JPanel card = new JPanel(new BorderLayout());
        card.setOpaque(true);
        card.setBackground(Color.WHITE);
        card.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true),
                new EmptyBorder(24, 24, 24, 24)));
        card.setPreferredSize(new Dimension(500, 650));
        card.setMinimumSize(new Dimension(500, 650));
        return card;
    }

    /**
     * GridBagLayout의 한 열에 모든 폼 요소를 동일한 FORM_WIDTH로 배치한다.
     * 각 입력창과 버튼은 같은 x 좌표와 너비를 사용한다.
     */
    private static JPanel createFormPanel() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        form.setPreferredSize(new Dimension(FORM_WIDTH, 590));
        form.setMinimumSize(new Dimension(FORM_WIDTH, 590));
        return form;
    }

    private static void addBrand(JPanel form, int row) {
        JLabel brand = new JLabel("SmartAcademic", SwingConstants.CENTER);
        brand.setFont(new Font("맑은 고딕", Font.BOLD, 27));
        brand.setForeground(NAVY);
        brand.setPreferredSize(new Dimension(FORM_WIDTH, 42));
        addFullWidth(form, brand, row, 0, 24);
    }

    private static void addHeading(JPanel form, int row, String title, String subtitle) {
        JPanel headingPanel = new JPanel();
        headingPanel.setOpaque(false);
        headingPanel.setLayout(new BoxLayout(headingPanel, BoxLayout.Y_AXIS));

        JLabel heading = new JLabel(title);
        heading.setFont(new Font("맑은 고딕", Font.BOLD, 23));
        heading.setForeground(TEXT);
        heading.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel description = new JLabel(subtitle);
        description.setFont(new Font("맑은 고딕", Font.PLAIN, 13));
        description.setForeground(MUTED);
        description.setAlignmentX(Component.CENTER_ALIGNMENT);

        headingPanel.add(heading);
        headingPanel.add(Box.createVerticalStrut(8));
        headingPanel.add(description);
        headingPanel.setPreferredSize(new Dimension(FORM_WIDTH, 66));
        addFullWidth(form, headingPanel, row, 0, 24);
    }

    private static void addField(JPanel form, int row, String label,
                                 JComponent field, String hint) {
        JPanel fieldPanel = new JPanel(new GridBagLayout());
        fieldPanel.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.CENTER;
        c.insets = new Insets(0, 0, 7, 0);

        JLabel title = new JLabel(label);
        title.setFont(BOLD);
        title.setForeground(TEXT);
        title.setHorizontalAlignment(SwingConstants.LEFT);
        fieldPanel.add(title, c);

        c.gridy = 1;
        c.insets = new Insets(0, 0, 0, 0);
        field.setFont(NORMAL);
        field.setForeground(TEXT);
        field.setBackground(Color.WHITE);
        field.setPreferredSize(new Dimension(FORM_WIDTH, 46));
        field.setMinimumSize(new Dimension(FORM_WIDTH, 46));
        field.setMaximumSize(new Dimension(FORM_WIDTH, 46));
        field.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true),
                new EmptyBorder(0, 12, 0, 12)));
        field.setToolTipText(hint);
        fieldPanel.add(field, c);

        fieldPanel.setPreferredSize(new Dimension(FORM_WIDTH, 77));
        addFullWidth(form, fieldPanel, row, 0, 16);
    }

    private static void addFullWidth(JPanel parent, JComponent component,
                                     int row, int top, int bottom) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = row;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.CENTER;
        c.insets = new Insets(top, 0, bottom, 0);
        c.ipadx = 0;
        parent.add(component, c);
    }

    private static JButton primaryButton(String text) {
        JButton button = new JButton(text);
        button.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        button.setFont(BOLD);
        button.setForeground(Color.WHITE);
        button.setBackground(BLUE);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(13, 18, 13, 18));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setPreferredSize(new Dimension(FORM_WIDTH, 50));
        button.setMinimumSize(new Dimension(FORM_WIDTH, 50));
        button.setMaximumSize(new Dimension(FORM_WIDTH, 50));
        button.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { button.setBackground(BLUE_DARK); }
            @Override public void mouseExited(MouseEvent e) { button.setBackground(BLUE); }
        });
        return button;
    }

    private static JLabel accountLinkLabel(String prefix, String linkText) {
        JLabel label = new JLabel("<html><span style='color:#69778C;'>"
                + escapeHtml(prefix) + "</span><a href='#' style='color:#2369DC;'>"
                + escapeHtml(linkText) + "</a></html>", SwingConstants.CENTER);
        label.setFont(new Font("맑은 고딕", Font.PLAIN, 13));
        label.setForeground(MUTED);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        label.setPreferredSize(new Dimension(FORM_WIDTH, 28));
        label.setMaximumSize(new Dimension(FORM_WIDTH, 28));
        return label;
    }

    private static JLabel smallNote(String text) {
        JLabel note = new JLabel(escapeHtml(text), SwingConstants.CENTER);
        note.setFont(new Font("맑은 고딕", Font.PLAIN, 11));
        note.setForeground(MUTED);
        note.setPreferredSize(new Dimension(FORM_WIDTH, 20));
        return note;
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
