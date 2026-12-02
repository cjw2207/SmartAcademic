package view;

import model.*;
import service.*;
import storage.ClientDataStore;
import service.CanvasApiService;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

public class MainFrame extends JFrame {
    private static final Color NAVY = new Color(16,30,54);
    private static final Color NAVY2 = new Color(31,51,80);
    private static final Color BLUE = new Color(59,130,246);
    private static final Color BG = new Color(245,247,252);
    private static final Color TEXT = new Color(31,41,55);
    private static final Color MUTED = new Color(100,116,139);
    private static final Color LINE = new Color(229,234,243);
    private static final Color GREEN = new Color(16,185,129);
    private static final Color AMBER = new Color(245,158,11);
    private static final Color RED = new Color(239,68,68);
    private static final Color PURPLE = new Color(139,92,246);
    private static final String FONT_FAMILY = resolveFontFamily();
    private static final Font REG = new Font(FONT_FAMILY, Font.PLAIN, 14);
    private static final Font MED = new Font(FONT_FAMILY, Font.BOLD, 14);

    private static String resolveFontFamily() {
        for (String family : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
            if ("Pretendard".equalsIgnoreCase(family)) return family;
        }
        return "맑은 고딕";
    }
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private AppData data = new AppData();
    private final ClientDataStore database;
    private final ClientDataStore.Account account;
    private final CanvasApiService canvasApi = new CanvasApiService();
    private final RiskAnalysisService riskService = new RiskAnalysisService();
    private boolean dataLoadFailed = false;
    private String currentPage = "dashboard";
    private final JPanel content = new JPanel(new BorderLayout());
    private JTextField globalSearch;
    private final Map<String,JButton> navButtons = new LinkedHashMap<>();
    private JLabel totalSubjects,totalAssignments,completedAssignments,riskAssignments;
    private JLabel monthLabel;
    private YearMonth shownMonth = YearMonth.now();
    private JTable subjectTable, assignmentTable, examTable;
    private DefaultTableModel subjectModel, assignmentModel, examModel;
    private JTextField subjectSearch, assignmentSearch, examSearch;
    private JComboBox<String> subjectFilter, assignmentStatusFilter, examSubjectFilter;
    private JPanel calendarGrid;
    private LocalDate selectedCalendarDate = LocalDate.now();
    private ClientDataStore.ProfileSettings profileSettings = new ClientDataStore.ProfileSettings();

    public MainFrame(ClientDataStore database, ClientDataStore.Account account) {
        this.database = database;
        this.account = account;
        try { profileSettings=database.loadProfileSettings(account); } catch(Exception ex) { profileSettings=new ClientDataStore.ProfileSettings(); }
        applyDefaults();
        setTitle("SmartAcademic | 학업 관리 시스템");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1120,760));
        setSize(1360,900);
        setLocationRelativeTo(null);
        loadData();
        buildShell();
        applyUserTheme();
        installAccountMenu();
        showPage(profileSettings.dashboardPage);
    }

    private void installAccountMenu() {
        JMenuBar bar=new JMenuBar();
        JMenu accountMenu=new JMenu("계정 / Account: " + account.username + " (" + account.role + ")");
        JMenuItem profileItem=new JMenuItem("내 프로필 및 개인설정");
        profileItem.addActionListener(e -> showProfileSettings());
        accountMenu.add(profileItem);
        JMenuItem change=new JMenuItem("비밀번호 변경 / Change password");
        change.addActionListener(e -> {
            JPasswordField oldP=new JPasswordField(20), newP=new JPasswordField(20);
            JPanel form=new JPanel(new GridLayout(0,1));
            form.add(new JLabel("Current password"));form.add(oldP);
            form.add(new JLabel("New password (12+ characters)"));form.add(newP);
            if(JOptionPane.showConfirmDialog(this,form,"Change password",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION){
                char[] oldValue=oldP.getPassword(), newValue=newP.getPassword();
                try {auth.AuthClient.changePassword(account,oldValue,newValue);message("Password changed");}
                catch(Exception ex){message("Error: "+ex.getMessage());}
                finally {java.util.Arrays.fill(oldValue,'\0');java.util.Arrays.fill(newValue,'\0');}
            }
        });
        accountMenu.add(change);
        if(account.isAdmin()){
            JMenuItem users=new JMenuItem("사용자 관리 / User management");
            users.addActionListener(e -> {
                try {
                    JTextArea area=new JTextArea(auth.AuthClient.listUsers(account),12,55);area.setEditable(false);
                    JOptionPane.showMessageDialog(this,new JScrollPane(area),"Registered users",JOptionPane.PLAIN_MESSAGE);
                }catch(Exception ex){message(ex.getMessage());}
            });
            accountMenu.add(users);
            JMenuItem add=new JMenuItem("사용자 추가 / Add user");
            add.addActionListener(e -> {
                JTextField name=new JTextField(20);JPasswordField pw=new JPasswordField(20);
                JComboBox<String> role=new JComboBox<>(new String[]{"USER","ADMIN"});
                JPanel f=new JPanel(new GridLayout(0,1));f.add(new JLabel("Username"));f.add(name);
                f.add(new JLabel("Password (12+ characters)"));f.add(pw);f.add(new JLabel("Role"));f.add(role);
                if(JOptionPane.showConfirmDialog(this,f,"Create user",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION){
                    char[] secret=pw.getPassword();
                    try{auth.AuthClient.register(name.getText(),secret,(String)role.getSelectedItem(),account);message("User created");}
                    catch(Exception ex){message("Error: "+ex.getMessage());}
                    finally{java.util.Arrays.fill(secret,'\0');}
                }
            });accountMenu.add(add);
        }
        JMenuItem exit=new JMenuItem("로그아웃 / Logout");
        exit.addActionListener(e -> {dispose();main.Main.launchLogin();});accountMenu.add(exit);
        bar.add(accountMenu);setJMenuBar(bar);
    }

    private void showProfileSettings() {
        JTextField displayName=new JTextField(profileSettings.displayName,22), department=new JTextField(profileSettings.department,22);
        JComboBox<String> year=new JComboBox<>(new String[]{"선택 안 함","1학년","2학년","3학년","4학년","기타"}); year.setSelectedItem(profileSettings.schoolYear.isBlank()?"선택 안 함":profileSettings.schoolYear);
        JTextField studentNo=new JTextField(profileSettings.studentNumber,22), semester=new JTextField(profileSettings.semester,22);
        JComboBox<String> scale=new JComboBox<>(new String[]{"4.5","4.3","4.0"}); scale.setSelectedItem(profileSettings.gradingScale);
        JTextField target=new JTextField(String.format(Locale.US,"%.2f",profileSettings.targetGpa),8);
        JComboBox<String> method=new JComboBox<>(new String[]{"가중치 반영","단순 평균"}); method.setSelectedIndex("simple".equals(profileSettings.gradeMethod)?1:0);
        JComboBox<String> theme=new JComboBox<>(new String[]{"라이트","다크"}); theme.setSelectedIndex("dark".equals(profileSettings.theme)?1:0);
        JComboBox<String> home=new JComboBox<>(new String[]{"대시보드","과목 관리","과제 관리","전체 달력","성적 계산"});
        String[] pages={"dashboard","subjects","assignments","calendar","grades"};
        for(int i=0;i<pages.length;i++)if(pages[i].equals(profileSettings.dashboardPage))home.setSelectedIndex(i);
        JComboBox<String> deadline=new JComboBox<>(new String[]{"전체 과제 표시","다가오는 과제 중심","마감 임박 우선"}); deadline.setSelectedIndex("upcoming".equals(profileSettings.deadlineDisplay)?1:"urgent".equals(profileSettings.deadlineDisplay)?2:0);
        JCheckBox notices=new JCheckBox("학업 알림 사용",profileSettings.notificationsEnabled);
        JPanel form=new JPanel(new GridBagLayout()); form.setBorder(new EmptyBorder(12,14,12,14));
        GridBagConstraints g=new GridBagConstraints(); g.insets=new Insets(5,6,5,6); g.fill=GridBagConstraints.HORIZONTAL; g.weightx=1;
        int row=0;
        addSettingRow(form,g,row++,"이름 / 닉네임",displayName); addSettingRow(form,g,row++,"학과 / 전공",department); addSettingRow(form,g,row++,"학년",year); addSettingRow(form,g,row++,"학번 (선택)",studentNo); addSettingRow(form,g,row++,"현재 학기",semester);
        addSettingRow(form,g,row++,"성적 만점 기준",scale); addSettingRow(form,g,row++,"목표 학점",target); addSettingRow(form,g,row++,"성적 계산 방식",method); addSettingRow(form,g,row++,"화면 테마",theme); addSettingRow(form,g,row++,"로그인 후 첫 화면",home); addSettingRow(form,g,row++,"과제 마감일 표시",deadline);
        g.gridx=0;g.gridy=row;g.gridwidth=2;form.add(notices,g);
        JTabbedPane tabs=new JTabbedPane(); tabs.addTab("프로필 및 학업",new JScrollPane(form));
        JPanel help=new JPanel(new BorderLayout(8,8)); help.setBorder(new EmptyBorder(18,18,18,18));
        help.add(new JLabel("설정은 현재 로그인한 계정에만 저장돼. 다른 계정의 프로필이나 Canvas 설정과 공유되지 않아."),BorderLayout.NORTH);
        tabs.addTab("개인정보 안내",help);
        if(JOptionPane.showConfirmDialog(this,tabs,"내 프로필 및 개인설정",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION)return;
        try {
            ClientDataStore.ProfileSettings v=new ClientDataStore.ProfileSettings();
            v.displayName=displayName.getText().trim(); v.department=department.getText().trim(); v.schoolYear="선택 안 함".equals(year.getSelectedItem())?"":String.valueOf(year.getSelectedItem()); v.studentNumber=studentNo.getText().trim(); v.semester=semester.getText().trim();
            v.gradingScale=String.valueOf(scale.getSelectedItem()); v.targetGpa=Double.parseDouble(target.getText().trim()); v.gradeMethod=method.getSelectedIndex()==1?"simple":"weighted"; v.theme=theme.getSelectedIndex()==1?"dark":"light"; v.dashboardPage=pages[home.getSelectedIndex()]; v.deadlineDisplay=deadline.getSelectedIndex()==1?"upcoming":deadline.getSelectedIndex()==2?"urgent":"all"; v.notificationsEnabled=notices.isSelected();
            database.saveProfileSettings(account,v); profileSettings=v; applyUserTheme();
            message("프로필과 개인설정을 저장했어.");
        } catch(NumberFormatException ex) { message("목표 학점은 숫자로 입력해줘. 예: 4.00"); }
          catch(Exception ex) { message("설정을 저장하지 못했어: "+ex.getMessage()); }
    }

    private void addSettingRow(JPanel panel,GridBagConstraints g,int row,String label,JComponent field) {
        g.gridy=row;g.gridwidth=1;g.weightx=0;g.gridx=0;panel.add(new JLabel(label),g);g.gridx=1;g.weightx=1;panel.add(field,g);
    }

    private void applyUserTheme() {
        Color panel="dark".equals(profileSettings.theme)?new Color(35,42,55):Color.WHITE;
        Color foreground="dark".equals(profileSettings.theme)?new Color(235,239,245):new Color(31,41,55);
        UIManager.put("Panel.background",panel); UIManager.put("OptionPane.background",panel); UIManager.put("OptionPane.messageForeground",foreground);
        UIManager.put("Label.foreground",foreground); UIManager.put("TextField.background",panel); UIManager.put("TextField.foreground",foreground);
        UIManager.put("ComboBox.background",panel); UIManager.put("ComboBox.foreground",foreground);
        SwingUtilities.updateComponentTreeUI(this);
    }

    private void applyDefaults() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch(Exception ignored) {}
        UIManager.put("Label.font", REG);
        UIManager.put("Button.font", MED);
        UIManager.put("TextField.font", REG);
        UIManager.put("ComboBox.font", REG);
        UIManager.put("CheckBox.font", REG);
        UIManager.put("OptionPane.messageFont", REG);
        UIManager.put("OptionPane.buttonFont", MED);
        UIManager.put("Table.font", REG);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("Table.background", Color.WHITE);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("Table.selectionBackground", new Color(219,234,254));
        UIManager.put("TableHeader.font", MED);
    }

    private void buildShell() {
        getContentPane().setLayout(new BorderLayout());
        getContentPane().setBackground(BG);

        JPanel side = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2=(Graphics2D)g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0,0,new Color(12,25,47),0,getHeight(),new Color(29,49,78)));
                g2.fillRect(0,0,getWidth(),getHeight());
                g2.dispose();
            }
        };
        side.setOpaque(false);
        side.setPreferredSize(new Dimension(276,0));
        side.setMinimumSize(new Dimension(276,0));

        JPanel navArea = new JPanel();
        navArea.setOpaque(false);
        navArea.setLayout(new BoxLayout(navArea,BoxLayout.Y_AXIS));

        JLabel brand = new JLabel("<html><b>SMART<br>ACADEMIC</b><br><span style='font-size:10px;color:#9FB1CC;letter-spacing:1px'>STUDENT WORKSPACE</span></html>");
        brand.setForeground(Color.WHITE);
        brand.setFont(new Font(FONT_FAMILY,Font.BOLD,24));
        brand.setBorder(new EmptyBorder(30,25,28,10));
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setMaximumSize(new Dimension(Integer.MAX_VALUE,145));
        navArea.add(brand);

        JLabel section = new JLabel("WORKSPACE");
        section.setForeground(new Color(125,148,178));
        section.setFont(new Font(FONT_FAMILY,Font.BOLD,10));
        section.setBorder(new EmptyBorder(5,25,12,0));
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.setMaximumSize(new Dimension(Integer.MAX_VALUE,32));
        navArea.add(section);

        addNav(navArea,"dashboard","dashboard","대시보드");
        addNav(navArea,"subjects","subjects","과목 관리");
        addNav(navArea,"assignments","assignments","과제 관리");
        addNav(navArea,"exams","exams","시험 일정");
        addNav(navArea,"calendar","calendar","전체 달력");
        addNav(navArea,"grades","grades","성적 계산");
        addNav(navArea,"planner","calendar","스마트 플래너");
        addNav(navArea,"focus","dashboard","집중 타이머");
        addNav(navArea,"exports","subjects","데이터 내보내기");

        side.add(navArea,BorderLayout.NORTH);

        JPanel profileHolder = new JPanel(new BorderLayout());
        profileHolder.setOpaque(false);
        profileHolder.setBorder(new EmptyBorder(0,16,18,16));

        JPanel profile = new ProfileCard(new BorderLayout(13,0));
        profile.setBorder(new EmptyBorder(13,14,13,13));
        profile.setPreferredSize(new Dimension(244,86));
        profile.setMinimumSize(new Dimension(244,86));
        profile.setMaximumSize(new Dimension(Integer.MAX_VALUE,86));

        JLabel avatar = new CircleAvatar("S");
        avatar.setPreferredSize(new Dimension(54,54));
        avatar.setMinimumSize(new Dimension(54,54));
        avatar.setMaximumSize(new Dimension(54,54));

        JPanel identity = new JPanel();
        identity.setOpaque(false);
        identity.setLayout(new BoxLayout(identity,BoxLayout.Y_AXIS));
        JLabel user = new JLabel(profileSettings.displayName.isBlank()?"내 학업 공간":profileSettings.displayName);
        user.setForeground(Color.WHITE);
        user.setFont(new Font(FONT_FAMILY,Font.BOLD,16));
        JLabel role = new JLabel(profileSettings.department.isBlank()?"개인 학업 관리":profileSettings.department);
        role.setForeground(new Color(185,199,219));
        role.setFont(new Font(FONT_FAMILY,Font.PLAIN,13));
        identity.add(Box.createVerticalGlue());
        identity.add(user);
        identity.add(Box.createVerticalStrut(5));
        identity.add(role);
        identity.add(Box.createVerticalGlue());

        JLabel chevron = new JLabel(new VectorIcon("chevron-down",18));
        chevron.setForeground(new Color(197,211,232));
        profile.add(avatar,BorderLayout.WEST);
        profile.add(identity,BorderLayout.CENTER);
        profile.add(chevron,BorderLayout.EAST);
        profileHolder.add(profile,BorderLayout.SOUTH);
        side.add(profileHolder,BorderLayout.SOUTH);

        getContentPane().add(side,BorderLayout.WEST);

        JPanel workspace = new JPanel(new BorderLayout());
        workspace.setBackground(BG);
        workspace.add(buildTopBar(),BorderLayout.NORTH);
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(26,30,28,30));
        workspace.add(content,BorderLayout.CENTER);
        getContentPane().add(workspace,BorderLayout.CENTER);
    }

    private JComponent buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout(16,0));
        bar.setBackground(new Color(251,252,255));
        bar.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,LINE),
            new EmptyBorder(12,28,12,28)));

        JPanel search = new JPanel(new BorderLayout(10,0));
        search.setBackground(new Color(242,245,251));
        search.setBorder(new CompoundBorder(new LineBorder(new Color(232,237,246),1,true),
            new EmptyBorder(0,13,0,13)));
        JLabel icon = new JLabel(new VectorIcon("search",17));
        icon.setForeground(MUTED);
        globalSearch = new JTextField();
        globalSearch.setOpaque(false); globalSearch.setBorder(BorderFactory.createEmptyBorder(9,0,9,0));
        globalSearch.setFont(REG); globalSearch.setForeground(TEXT);
        globalSearch.setToolTipText("과목, 과제, 시험 통합 검색");
        globalSearch.addActionListener(e -> performGlobalSearch());
        search.add(icon,BorderLayout.WEST); search.add(globalSearch,BorderLayout.CENTER);
        search.setPreferredSize(new Dimension(390,42));
        bar.add(search,BorderLayout.WEST);

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0)); tools.setOpaque(false);
        JButton alert = topIconButton("bell","학업 알림");
        alert.addActionListener(e -> showNotifications());
        JButton settings = topIconButton("settings","프로필 및 개인설정");
        settings.addActionListener(e -> showProfileSettings());
        tools.add(alert); tools.add(settings);
        bar.add(tools,BorderLayout.EAST);
        return bar;
    }

    private JButton topIconButton(String type,String tip) {
        JButton b=new JButton(new VectorIcon(type,18));
        b.setToolTipText(tip); b.setPreferredSize(new Dimension(38,38));
        b.setBackground(new Color(251,252,255)); b.setOpaque(true);
        b.setBorder(new LineBorder(new Color(232,237,246),1,true));
        b.setFocusPainted(false); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private void performGlobalSearch() {
        String q=globalSearch.getText().trim().toLowerCase();
        if(q.isEmpty()) return;
        List<String> hits=new ArrayList<>();
        for(Subject x:data.subjects) if((x.getName()+" "+x.getProfessor()).toLowerCase().contains(q))
            hits.add("[과목] "+x.getName()+" · "+x.getProfessor());
        for(Assignment x:data.assignments) if(x.getTitle().toLowerCase().contains(q))
            hits.add("[과제] "+x.getTitle()+" · "+x.getDueDate());
        for(Exam x:data.exams) if((x.getTitle()+" "+x.getScope()).toLowerCase().contains(q))
            hits.add("[시험] "+x.getTitle()+" · "+x.getExamDate());
        JOptionPane.showMessageDialog(this,hits.isEmpty()?"검색 결과가 없어.":String.join("\n",hits),
            "통합 검색",JOptionPane.INFORMATION_MESSAGE);
    }

    private void showNotifications() {
        if(!profileSettings.notificationsEnabled){message("개인설정에서 학업 알림이 꺼져 있어.");return;}
        List<String> notices=new ArrayList<>();
        LocalDate today=LocalDate.now();
        for(Assignment a:data.assignments) {
            long d=java.time.temporal.ChronoUnit.DAYS.between(today,a.getDueDate());
            if(d<0) notices.add("마감 초과 · "+a.getTitle());
            else if(d<=7) notices.add("과제 D-"+d+" · "+a.getTitle());
        }
        for(Exam e:data.exams) {
            long d=java.time.temporal.ChronoUnit.DAYS.between(today,e.getExamDate());
            if(d>=0&&d<=7) notices.add("시험 D-"+d+" · "+e.getTitle());
        }
        if(notices.isEmpty()) notices.add("현재 확인할 알림이 없어.");
        JOptionPane.showMessageDialog(this,String.join("\n",notices),"학업 알림",JOptionPane.INFORMATION_MESSAGE);
    }

    private void addNav(JPanel side,String key,String icon,String title) {
        JButton b = new JButton(title, new VectorIcon(icon,20));
        b.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setIconTextGap(18);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE,56));
        b.setPreferredSize(new Dimension(276,56));
        b.setMinimumSize(new Dimension(276,56));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setOpaque(true); b.setContentAreaFilled(true); b.setBorderPainted(false); b.setFocusPainted(false);
        b.setForeground(new Color(203,213,225)); b.setBackground(new Color(12,25,47));
        b.setFont(new Font(FONT_FAMILY,Font.PLAIN,15));
        b.setBorder(new EmptyBorder(0,26,0,8));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addMouseListener(new MouseAdapter(){
            public void mouseEntered(MouseEvent e){if(!key.equals(currentPage))b.setBackground(new Color(48,67,96));}
            public void mouseExited(MouseEvent e){if(!key.equals(currentPage))b.setBackground(new Color(12,25,47));}
        });
        b.addActionListener(e -> showPage(key));
        navButtons.put(key,b);
        side.add(b);
    }

    private void showPage(String page) {
        currentPage = page;
        for(Map.Entry<String,JButton> e:navButtons.entrySet()) {
            boolean active=e.getKey().equals(page);
            e.getValue().setBackground(active?new Color(59,130,246):new Color(15,27,48));
            e.getValue().setForeground(active?Color.WHITE:new Color(203,213,225));
            e.getValue().setFont(new Font(FONT_FAMILY,active?Font.BOLD:Font.PLAIN,15));
        }
        content.removeAll();
        switch(page) {
            case "subjects": content.add(subjectPage()); break;
            case "assignments": content.add(assignmentPage()); break;
            case "exams": content.add(examPage()); break;
            case "calendar": content.add(calendarPage()); break;
            case "grades": content.add(gradePage()); break;
            case "planner": content.add(plannerPage()); break;
            case "focus": content.add(focusPage()); break;
            case "exports": content.add(exportPage()); break;
            default: content.add(dashboardPage());
        }
        content.revalidate(); content.repaint();
    }

    private JPanel pageHeader(String title,String subtitle) {
        JPanel p=new JPanel(new BorderLayout()); p.setOpaque(false);
        JLabel overline=new JLabel("SMART ACADEMIC  /  WORKSPACE");
        overline.setFont(new Font(FONT_FAMILY,Font.BOLD,9)); overline.setForeground(new Color(100,130,174));
        JLabel t=new JLabel(title); t.setFont(new Font(FONT_FAMILY,Font.BOLD,29)); t.setForeground(new Color(15,23,42));
        JLabel sub=new JLabel(subtitle); sub.setFont(new Font(FONT_FAMILY,Font.PLAIN,13)); sub.setForeground(MUTED);
        JPanel labels=new JPanel(); labels.setOpaque(false); labels.setLayout(new BoxLayout(labels,BoxLayout.Y_AXIS));
        labels.add(overline); labels.add(Box.createVerticalStrut(7)); labels.add(t); labels.add(Box.createVerticalStrut(5)); labels.add(sub);
        p.setBorder(new EmptyBorder(0,2,8,0));
        p.add(labels,BorderLayout.WEST); return p;
    }

    private JPanel dashboardPage() {
        // 대시보드는 화면 높이가 작거나 배율이 커져도 카드가 다른 영역을 덮지 않도록
        // 세로 스크롤 + 명시적인 행 높이로 구성한다.
        JPanel root = new JPanel(new BorderLayout());
        root.setOpaque(false);
        root.add(pageHeader("학업 대시보드", "이번 학기의 과제, 시험 및 학업 진행 상황을 한눈에 확인하세요."), BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(new EmptyBorder(4, 0, 12, 4));

        JPanel cards = new JPanel(new GridLayout(1, 4, 14, 0));
        cards.setOpaque(false);
        cards.setAlignmentX(Component.LEFT_ALIGNMENT);
        totalSubjects = statCard(cards, "subjects", "등록 과목", String.valueOf(data.subjects.size()), BLUE);
        totalAssignments = statCard(cards, "assignments", "전체 과제", String.valueOf(data.assignments.size()), GREEN);
        completedAssignments = statCard(cards, "completed", "완료 과제", String.valueOf(countCompleted()), PURPLE);
        riskAssignments = statCard(cards, "warning", "주의/위험 과제", String.valueOf(countConcern()), RED);
        cards.setPreferredSize(new Dimension(1100, 132));
        cards.setMinimumSize(new Dimension(700, 132));
        cards.setMaximumSize(new Dimension(Integer.MAX_VALUE, 132));
        body.add(cards);
        body.add(Box.createVerticalStrut(16));

        JPanel center = new JPanel(new GridLayout(1, 2, 16, 0));
        center.setOpaque(false);
        center.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(panel("다가오는 일정", dashboardAgenda()));
        center.add(darkPanel("학업 진행 현황", dashboardWorkload()));
        center.setPreferredSize(new Dimension(1100, 300));
        center.setMinimumSize(new Dimension(700, 260));
        center.setMaximumSize(new Dimension(Integer.MAX_VALUE, 300));
        body.add(center);
        body.add(Box.createVerticalStrut(16));

        JPanel bottom = new JPanel(new GridLayout(1, 2, 16, 0));
        bottom.setOpaque(false);
        bottom.setAlignmentX(Component.LEFT_ALIGNMENT);
        bottom.add(panel("마감 임박 과제", dashboardRiskTable()));
        bottom.add(panel("이번 주 학업 요약", dashboardWeekSummary()));
        bottom.setPreferredSize(new Dimension(1100, 320));
        bottom.setMinimumSize(new Dimension(700, 280));
        bottom.setMaximumSize(new Dimension(Integer.MAX_VALUE, 320));
        body.add(bottom);

        JScrollPane dashboardScroll = new JScrollPane(body);
        dashboardScroll.setBorder(BorderFactory.createEmptyBorder());
        dashboardScroll.setOpaque(false);
        dashboardScroll.getViewport().setOpaque(false);
        dashboardScroll.getVerticalScrollBar().setUnitIncrement(18);
        dashboardScroll.getHorizontalScrollBar().setUnitIncrement(18);
        dashboardScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        root.add(dashboardScroll, BorderLayout.CENTER);
        return root;
    }

    private JLabel statCard(JPanel parent,String icon,String title,String value,Color accent) {
        JPanel p=new PremiumCard(new BorderLayout(0,12));
        p.setBorder(new EmptyBorder(18,19,17,19));
        JPanel top=new JPanel(new BorderLayout(9,0));top.setOpaque(false);
        JLabel symbol=new JLabel(new VectorIcon(icon,20),SwingConstants.CENTER);
        symbol.setOpaque(true);symbol.setBackground(new Color(accent.getRed(),accent.getGreen(),accent.getBlue(),24));
        symbol.setForeground(accent);
        symbol.setPreferredSize(new Dimension(38,38));
        symbol.setBorder(new EmptyBorder(5,5,5,5));
        JLabel caption=new JLabel(title);caption.setForeground(MUTED);caption.setFont(MED);
        top.add(symbol,BorderLayout.WEST);top.add(caption,BorderLayout.CENTER);
        JLabel num=new JLabel(value);num.setForeground(TEXT);num.setFont(new Font(FONT_FAMILY,Font.BOLD,32));
        JPanel bottom=new JPanel(new BorderLayout());bottom.setOpaque(false);
        bottom.add(num,BorderLayout.WEST);
        JLabel unit=new JLabel("항목");unit.setForeground(MUTED);unit.setFont(REG);
        bottom.add(unit,BorderLayout.EAST);
        p.add(top,BorderLayout.NORTH);p.add(bottom,BorderLayout.CENTER);
        parent.add(p);return num;
    }

    private JPanel panel(String title,Component body) {
        JPanel p=new PremiumCard(new BorderLayout(0,14));
        p.setBorder(new EmptyBorder(18,19,18,19));
        JLabel h=new JLabel(title);h.setFont(new Font(FONT_FAMILY,Font.BOLD,15));h.setForeground(TEXT);
        p.add(h,BorderLayout.NORTH);p.add(body,BorderLayout.CENTER);return p;
    }

    private JPanel darkPanel(String title,Component body) {
        JPanel p=new DarkCard(new BorderLayout(0,14));
        p.setBorder(new EmptyBorder(18,19,18,19));
        JLabel h=new JLabel(title); h.setFont(new Font(FONT_FAMILY,Font.BOLD,15)); h.setForeground(Color.WHITE);
        p.add(h,BorderLayout.NORTH); p.add(body,BorderLayout.CENTER);
        return p;
    }

    private JPanel darkProgressLine(String label,long count,Color color) {
        JPanel p=new JPanel(new BorderLayout(8,0)); p.setOpaque(false);
        JLabel l=new JLabel(label); l.setForeground(new Color(190,204,224));
        JLabel n=new JLabel(String.valueOf(count)); n.setForeground(color); n.setFont(MED);
        p.add(l,BorderLayout.WEST); p.add(n,BorderLayout.EAST);
        p.setBorder(new EmptyBorder(8,0,8,0)); return p;
    }

    private JComponent dashboardAgenda() {
        JPanel p=new JPanel(); p.setOpaque(false); p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        List<AgendaItem> items=new ArrayList<>();
        for(Assignment a:data.assignments) items.add(new AgendaItem(a.getDueDate(),a.getTitle(),"과제",BLUE));
        for(Exam e:data.exams) items.add(new AgendaItem(e.getExamDate(),e.getTitle(),"시험",PURPLE));
        items.sort(Comparator.comparing(x->x.date));
        int shown=0;
        for(AgendaItem item:items) {
            if(item.date.isBefore(LocalDate.now().minusDays(1))) continue;
            p.add(agendaRow(item)); p.add(Box.createVerticalStrut(7));
            if(++shown==5) break;
        }
        if(shown==0) p.add(emptyLabel("예정된 과제와 시험이 없어."));
        JScrollPane scroll=new JScrollPane(p);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false); scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        return scroll;
    }

    private JPanel agendaRow(AgendaItem item) {
        JPanel row=new JPanel(new BorderLayout(10,0)); row.setBackground(new Color(248,250,252));
        row.setBorder(new EmptyBorder(9,10,9,10));
        JLabel dot=new JLabel(new DotIcon(item.color));
        JLabel name=new JLabel(item.title+"  ·  "+item.type); name.setForeground(TEXT); name.setFont(MED);
        JLabel date=new JLabel(item.date.format(DATE)); date.setForeground(MUTED);
        row.add(dot,BorderLayout.WEST); row.add(name,BorderLayout.CENTER); row.add(date,BorderLayout.EAST);
        return row;
    }

    private JComponent dashboardWorkload() {
        JPanel p=new JPanel(); p.setOpaque(false); p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        long todo=data.assignments.stream().filter(a->a.getProgressPercent()==0).count();
        long doing=data.assignments.stream().filter(a->a.getProgressPercent()>0&&a.getProgressPercent()<100).count();
        long finished=countCompleted();
        p.add(darkProgressLine("할 일",todo,new Color(125,180,255)));
        p.add(darkProgressLine("진행 중",doing,new Color(251,191,36)));
        p.add(darkProgressLine("완료",finished,new Color(52,211,153)));
        p.add(Box.createVerticalStrut(12));
        int total=data.assignments.size();
        int percent=total==0?0:(int)Math.round(finished*100.0/total);
        JLabel summary=new JLabel("전체 과제 완료율  "+percent+"%");
        summary.setFont(MED); summary.setForeground(Color.WHITE); p.add(summary);
        JProgressBar bar=new JProgressBar(0,100); bar.setValue(percent); bar.setStringPainted(true);
        bar.setForeground(new Color(52,211,153)); bar.setBackground(new Color(58,76,105)); bar.setBorderPainted(false);
        bar.setOpaque(true);
        p.add(bar); return p;
    }

    private JPanel progressLine(String label,long count,Color color) {
        JPanel p=new JPanel(new BorderLayout(8,0)); p.setOpaque(false);
        JLabel l=new JLabel(label); l.setForeground(MUTED);
        JLabel n=new JLabel(String.valueOf(count)); n.setForeground(color); n.setFont(MED);
        p.add(l,BorderLayout.WEST); p.add(n,BorderLayout.EAST);
        p.setBorder(new EmptyBorder(8,0,8,0)); return p;
    }

    private JComponent dashboardRiskTable() {
        DefaultTableModel m=readOnlyModel("과제","마감일","진행률","상태");
        for(Assignment a:data.assignments) {
            String status=status(a);
            if(isConcern(status)) m.addRow(new Object[]{a.getTitle(),a.getDueDate(),a.getProgressPercent()+"%",status});
        }
        if(m.getRowCount()==0) return emptyLabel("현재 주의 또는 위험 과제가 없어.");
        JTable t=styledTable(m); statusRenderer(t,3); JScrollPane sp=new JScrollPane(t);sp.setBorder(new LineBorder(LINE,1,true));sp.getVerticalScrollBar().setUnitIncrement(14);return sp;
    }

    private JComponent dashboardWeekSummary() {
        JPanel p=new JPanel(); p.setOpaque(false); p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        LocalDate today=LocalDate.now(), end=today.plusDays(7);
        long assignments=data.assignments.stream().filter(a->!a.getDueDate().isBefore(today)&&!a.getDueDate().isAfter(end)).count();
        long exams=data.exams.stream().filter(e->!e.getExamDate().isBefore(today)&&!e.getExamDate().isAfter(end)).count();
        long overdue=data.assignments.stream().filter(a->a.getDueDate().isBefore(today)).count();
        p.add(progressLine("7일 이내 마감 과제",assignments,BLUE));
        p.add(progressLine("7일 이내 시험",exams,PURPLE));
        p.add(progressLine("마감 초과 과제",overdue,RED));
        p.add(Box.createVerticalStrut(4));
        p.add(new WeekMiniChart(data.assignments,data.exams));
        p.add(Box.createVerticalStrut(6));
        JButton calendar=new JButton("전체 달력 열기  ->"); styleButton(calendar,BLUE,Color.WHITE);
        calendar.addActionListener(e->showPage("calendar")); p.add(Box.createVerticalStrut(8)); p.add(calendar);
        return p;
    }

    private JPanel subjectPage() {
        subjectModel=new DefaultTableModel(new Object[]{"과목명","담당 교수","학점","ID","선택",""},0) {
            @Override public boolean isCellEditable(int row,int column) { return column==4; }
            @Override public Class<?> getColumnClass(int column) { return column==4 ? Boolean.class : Object.class; }
        };
        subjectSearch=searchField("과목명 또는 담당 교수 검색");
        subjectTable=styledTable(subjectModel); subjectTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        hideColumn(subjectTable,3);
        TableColumn subjectCheckColumn=subjectTable.getColumnModel().getColumn(3);
        subjectCheckColumn.setHeaderValue("선택");
        subjectCheckColumn.setPreferredWidth(58); subjectCheckColumn.setMinWidth(58); subjectCheckColumn.setMaxWidth(58);
        ((JCheckBox)subjectTable.getDefaultRenderer(Boolean.class)).setHorizontalAlignment(SwingConstants.CENTER);
        styleActionColumn(subjectTable);
        JPanel toolbar=toolbar(subjectSearch);
        JButton add=primary("+ 과목 추가"); add.addActionListener(e->addSubject());
        JButton canvas= new JButton("Canvas 과목 가져오기"); canvas.addActionListener(e->importCanvasCourses());
        toolbar.add(add); toolbar.add(canvas);
        JButton deleteSelected=secondary("체크 항목 삭제"); deleteSelected.addActionListener(e->deleteSelectedRows("subject")); toolbar.add(deleteSelected);
        JPanel root=managementPage("과목 관리","수강 과목과 담당 교수, 학점을 관리하세요.",toolbar,subjectTable);
        refreshSubjectTable(); return root;
    }

    private JPanel assignmentPage() {
        assignmentModel=new DefaultTableModel(new Object[]{"과목","과제명","마감일","진행률","상태","ID","선택",""},0) {
            @Override public boolean isCellEditable(int row,int column) { return column==6; }
            @Override public Class<?> getColumnClass(int column) { return column==6 ? Boolean.class : Object.class; }
        };
        assignmentSearch=searchField("과제명 검색");
        subjectFilter=new JComboBox<>(); subjectFilter.addItem("전체 과목");
        for(Subject s:data.subjects) subjectFilter.addItem(s.getName());
        assignmentStatusFilter=new JComboBox<>(new String[]{"전체","진행 중","마감 지남","완료"});
        JPanel toolbar=toolbar(assignmentSearch);
        styleCombo(subjectFilter); styleCombo(assignmentStatusFilter);
        toolbar.add(subjectFilter); toolbar.add(assignmentStatusFilter);
        JButton add=primary("+ 과제 추가"); add.addActionListener(e->addAssignment()); toolbar.add(add);
        JButton canvasAssignments=new JButton("Canvas 과제 가져오기"); canvasAssignments.addActionListener(e->importCanvasAssignments()); toolbar.add(canvasAssignments);
        JButton deleteSelected=secondary("체크 항목 삭제"); deleteSelected.addActionListener(e->deleteSelectedRows("assignment")); toolbar.add(deleteSelected);
        assignmentTable=styledTable(assignmentModel); assignmentTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        hideColumn(assignmentTable,5);
        TableColumn assignmentCheckColumn=assignmentTable.getColumnModel().getColumn(5);
        assignmentCheckColumn.setHeaderValue("선택");
        assignmentCheckColumn.setPreferredWidth(58); assignmentCheckColumn.setMinWidth(58); assignmentCheckColumn.setMaxWidth(58);
        styleActionColumn(assignmentTable); statusRenderer(assignmentTable,4);
        assignmentSearch.getDocument().addDocumentListener(simpleChange(()->refreshAssignmentTable()));
        subjectFilter.addActionListener(e->refreshAssignmentTable());
        assignmentStatusFilter.addActionListener(e->refreshAssignmentTable());
        JPanel root=managementPage("과제 관리","과제 마감일과 세부 작업 진행 상황을 관리하세요.",toolbar,assignmentTable);
        refreshAssignmentTable(); return root;
    }

    private JPanel examPage() {
        examModel=new DefaultTableModel(new Object[]{"과목","시험명","시험일","시험 범위","ID","선택",""},0) {
            @Override public boolean isCellEditable(int row,int column) { return column==5; }
            @Override public Class<?> getColumnClass(int column) { return column==5 ? Boolean.class : Object.class; }
        };
        examSearch=searchField("시험명 또는 시험 범위 검색");
        examSubjectFilter=new JComboBox<>(); examSubjectFilter.addItem("전체 과목");
        for(Subject s:data.subjects) examSubjectFilter.addItem(s.getName());
        JPanel toolbar=toolbar(examSearch); styleCombo(examSubjectFilter); toolbar.add(examSubjectFilter);
        JButton add=primary("+ 시험 추가"); add.addActionListener(e->addExam()); toolbar.add(add);
        JButton deleteSelected=secondary("체크 항목 삭제"); deleteSelected.addActionListener(e->deleteSelectedRows("exam")); toolbar.add(deleteSelected);
        examTable=styledTable(examModel); examTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); hideColumn(examTable,4);
        TableColumn examCheckColumn=examTable.getColumnModel().getColumn(4);
        examCheckColumn.setHeaderValue("선택");
        examCheckColumn.setPreferredWidth(58); examCheckColumn.setMinWidth(58); examCheckColumn.setMaxWidth(58);
        styleActionColumn(examTable);
        examSearch.getDocument().addDocumentListener(simpleChange(()->refreshExamTable()));
        examSubjectFilter.addActionListener(e->refreshExamTable());
        JPanel root=managementPage("시험 일정","시험 날짜와 범위를 확인하고 관리하세요.",toolbar,examTable);
        refreshExamTable(); return root;
    }

    private JPanel managementPage(String title,String subtitle,JPanel toolbar,JTable table) {
        JPanel p=new JPanel(new BorderLayout(0,16)); p.setOpaque(false);
        p.add(pageHeader(title,subtitle),BorderLayout.NORTH);
        JPanel center=new JPanel(new BorderLayout(0,12)); center.setOpaque(false);
        center.add(toolbar,BorderLayout.NORTH);
        JPanel tableCard=new PremiumCard(new BorderLayout(0,10));
        tableCard.setBorder(new EmptyBorder(15,15,13,15));
        JPanel tableHeading=new JPanel(new BorderLayout());
        tableHeading.setOpaque(false);
        JLabel tableTitle=new JLabel("등록 데이터");
        tableTitle.setFont(new Font(FONT_FAMILY,Font.BOLD,14)); tableTitle.setForeground(TEXT);
        JLabel tableMeta=new JLabel("행 오른쪽 메뉴에서 상세 보기 및 관리");
        tableMeta.setFont(new Font(FONT_FAMILY,Font.PLAIN,11)); tableMeta.setForeground(MUTED);
        tableHeading.add(tableTitle,BorderLayout.WEST); tableHeading.add(tableMeta,BorderLayout.EAST);
        JScrollPane scroll=new JScrollPane(table);
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.setBorder(new LineBorder(LINE,1,true));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        tableCard.add(tableHeading,BorderLayout.NORTH);
        tableCard.add(scroll,BorderLayout.CENTER);center.add(tableCard,BorderLayout.CENTER);
        JLabel hint=new JLabel("목록 오른쪽 ‘선택’ 체크박스로 여러 항목을 고른 뒤 ‘체크 항목 삭제’를 누르거나, 행 오른쪽 메뉴에서 개별 관리할 수 있어.");
        hint.setForeground(MUTED); hint.setFont(new Font(FONT_FAMILY,Font.PLAIN,12));
        center.add(hint,BorderLayout.SOUTH); p.add(center,BorderLayout.CENTER); return p;
    }

    private JPanel toolbar(JTextField search) {
        JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,9,0)); p.setOpaque(false);
        search.setPreferredSize(new Dimension(285,42)); p.add(search); return p;
    }

    private JPanel calendarPage() {
        JPanel root=new JPanel(new BorderLayout(0,16)); root.setOpaque(false);
        root.add(pageHeader("전체 달력","과제 마감일과 시험 일정을 월간 단위로 확인하세요."),BorderLayout.NORTH);
        JPanel wrapper=new PremiumCard(new BorderLayout(0,12));
        wrapper.setBorder(new EmptyBorder(18,18,18,18));
        JPanel top=new JPanel(new BorderLayout()); top.setOpaque(false);
        JButton prev=secondary("< 이전 달"), next=secondary("다음 달 >");
        monthLabel=new JLabel("",SwingConstants.CENTER); monthLabel.setFont(new Font(FONT_FAMILY,Font.BOLD,20)); monthLabel.setForeground(TEXT);
        prev.addActionListener(e->{shownMonth=shownMonth.minusMonths(1);renderCalendar();});
        next.addActionListener(e->{shownMonth=shownMonth.plusMonths(1);renderCalendar();});
        top.add(prev,BorderLayout.WEST); top.add(monthLabel,BorderLayout.CENTER); top.add(next,BorderLayout.EAST);
        wrapper.add(top,BorderLayout.NORTH);
        calendarGrid=new JPanel(new GridLayout(0,7,5,5)); calendarGrid.setOpaque(false);
        wrapper.add(calendarGrid,BorderLayout.CENTER);
        root.add(wrapper,BorderLayout.CENTER);
        root.add(calendarSelectionPanel(),BorderLayout.SOUTH);
        renderCalendar(); return root;
    }

    private JPanel calendarSelectionPanel() {
        JPanel p=new PremiumCard(new BorderLayout(0,8));
        p.setBorder(new EmptyBorder(14,18,14,18));
        JLabel title=new JLabel("선택한 날짜 일정"); title.setFont(MED); title.setForeground(TEXT);
        p.add(title,BorderLayout.NORTH);
        JPanel list=new JPanel(new FlowLayout(FlowLayout.LEFT,10,6)); list.setOpaque(false);
        for(Assignment a:data.assignments) if(a.getDueDate().equals(selectedCalendarDate)) list.add(chip("과제 · "+a.getTitle(),BLUE));
        for(Exam e:data.exams) if(e.getExamDate().equals(selectedCalendarDate)) list.add(chip("시험 · "+e.getTitle(),PURPLE));
        if(list.getComponentCount()==0) list.add(new JLabel(selectedCalendarDate.format(DATE)+" 일정 없음"));
        p.add(list,BorderLayout.CENTER); return p;
    }

    private void renderCalendar() {
        if(calendarGrid==null||monthLabel==null)return;
        monthLabel.setText(shownMonth.getYear()+"년 "+shownMonth.getMonthValue()+"월");
        calendarGrid.removeAll();
        String[] days={"일","월","화","수","목","금","토"};
        for(String d:days){JLabel l=new JLabel(d,SwingConstants.CENTER);l.setFont(MED);l.setForeground(MUTED);calendarGrid.add(l);}
        LocalDate first=shownMonth.atDay(1);
        int offset=first.getDayOfWeek().getValue()%7;
        for(int i=0;i<offset;i++) calendarGrid.add(new JLabel(""));
        for(int day=1;day<=shownMonth.lengthOfMonth();day++) {
            LocalDate date=shownMonth.atDay(day);
            int taskCount=(int)data.assignments.stream().filter(a->a.getDueDate().equals(date)).count();
            int examCount=(int)data.exams.stream().filter(e->e.getExamDate().equals(date)).count();
            JButton cell=new JButton("<html><div style='text-align:left;padding:3px'><b>"+day+"</b><br><span style='color:#3B82F6'>"+(taskCount>0?"과제 "+taskCount:"")+"</span><br><span style='color:#8B5CF6'>"+(examCount>0?"시험 "+examCount:"")+"</span></div></html>");
            cell.setHorizontalAlignment(SwingConstants.LEFT); cell.setVerticalAlignment(SwingConstants.TOP);
            cell.setOpaque(true); cell.setContentAreaFilled(true); cell.setBackground(date.equals(selectedCalendarDate)?new Color(219,234,254):Color.WHITE);
            cell.setForeground(TEXT); cell.setBorder(new LineBorder(date.equals(LocalDate.now())?BLUE:LINE,date.equals(LocalDate.now())?2:1));
            cell.setFont(new Font(FONT_FAMILY,Font.PLAIN,12)); cell.setPreferredSize(new Dimension(100,74));
            cell.addActionListener(e->{selectedCalendarDate=date;showPage("calendar");});
            calendarGrid.add(cell);
        }
        while(calendarGrid.getComponentCount()%7!=0)calendarGrid.add(new JLabel(""));
        calendarGrid.revalidate();calendarGrid.repaint();
    }

    private JPanel gradePage() {
        JPanel p=new JPanel(new BorderLayout(0,18));p.setOpaque(false);
        p.add(pageHeader("성적 계산","평가 항목별 반영 비율과 점수로 최종 환산 점수를 계산하세요."),BorderLayout.NORTH);
        JPanel card=new PremiumCard(new BorderLayout(0,18));card.setBorder(new EmptyBorder(24,26,24,26));
        JLabel guide=new JLabel("반영 비율의 합계는 100%가 되어야 해. 점수는 0~100점으로 입력해.");guide.setForeground(MUTED);card.add(guide,BorderLayout.NORTH);
        String[] names={"출석","과제","중간고사","기말고사"},weights0={"10","30","30","30"},scores0={"100","90","80","70"};
        JTextField[] weights=new JTextField[4],scores=new JTextField[4];
        JPanel grid=new JPanel(new GridLayout(5,3,14,14));grid.setOpaque(false);
        for(String h:new String[]{"평가 항목","반영 비율 (%)","취득 점수"}){JLabel l=new JLabel(h);l.setFont(MED);l.setForeground(TEXT);grid.add(l);}
        for(int i=0;i<4;i++){grid.add(new JLabel(names[i]));weights[i]=input(weights0[i]);scores[i]=input(scores0[i]);grid.add(weights[i]);grid.add(scores[i]);}
        card.add(grid,BorderLayout.CENTER);
        JLabel result=new JLabel("환산 점수: 계산 전");result.setFont(new Font(FONT_FAMILY,Font.BOLD,20));result.setForeground(BLUE);
        JButton calc=primary("성적 계산");calc.addActionListener(e->{try{double[] w=new double[4],sc=new double[4];for(int i=0;i<4;i++){w[i]=Double.parseDouble(weights[i].getText());sc[i]=Double.parseDouble(scores[i].getText());if(w[i]<0||w[i]>100||sc[i]<0||sc[i]>100)throw new IllegalArgumentException("비율과 점수는 0~100 범위여야 해.");}double sum=Arrays.stream(w).sum();if(Math.abs(sum-100)>0.0001)throw new IllegalArgumentException("반영 비율 합계가 100%여야 해.");double score; if("simple".equals(profileSettings.gradeMethod)){score=Arrays.stream(sc).average().orElse(0);}else{score=new GradeService().calculate(w,sc);} double gpa=score/100.0*Double.parseDouble(profileSettings.gradingScale); result.setText(String.format(Locale.US,"환산 점수: %.1f점  |  %.2f / %.1f (목표 %.2f)",score,gpa,Double.parseDouble(profileSettings.gradingScale),profileSettings.targetGpa));}catch(Exception ex){message(ex.getMessage()==null?"숫자를 확인해줘.":ex.getMessage());}});
        JPanel south=new JPanel(new FlowLayout(FlowLayout.LEFT,10,0));south.setOpaque(false);south.add(calc);south.add(result);p.add(card,BorderLayout.CENTER);p.add(south,BorderLayout.SOUTH);return p;
    }

    private void showCanvasSettings() {
        ClientDataStore.CanvasSettings saved;
        try { saved=database.loadCanvasSettings(account); }
        catch(Exception ex){ message("Canvas 설정을 불러오지 못했어: "+ex.getMessage()); return; }

        JTextField url=input(saved.baseUrl);
        JPasswordField token=new JPasswordField(saved.token,26);
        JPanel panel=new JPanel(new GridBagLayout());
        panel.setBorder(new EmptyBorder(12,12,12,12));
        GridBagConstraints gc=new GridBagConstraints(); gc.gridx=0;gc.gridy=0;gc.weightx=1;gc.fill=GridBagConstraints.HORIZONTAL;gc.insets=new Insets(5,4,5,4);
        gc.anchor=GridBagConstraints.WEST; panel.add(new JLabel("학교 Canvas 주소"),gc);
        gc.gridy++;panel.add(url,gc);
        gc.gridy++;panel.add(new JLabel("개인 API 토큰"),gc);
        gc.gridy++;panel.add(token,gc);
        JLabel savedInfo=new JLabel(saved.token.isBlank()?"아직 이 계정에 저장된 API 설정이 없어.":"이 계정의 Canvas 설정을 불러왔어.");
        savedInfo.setForeground(MUTED);gc.gridy++;panel.add(savedInfo,gc);
        JButton help=new JButton("API 설정 방법 도움말");
        gc.gridy++;gc.anchor=GridBagConstraints.EAST;panel.add(help,gc);
        help.addActionListener(e->showCanvasHelpWizard());

        Object[] options={"저장하고 닫기","설정 삭제","취소"};
        int choice=JOptionPane.showOptionDialog(this,panel,"Canvas API 설정 · "+account.username,
                JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,options,options[0]);
        if(choice==0){
            String base=url.getText().trim(), secret=new String(token.getPassword()).trim();
            try {
                CanvasApiService.normalizeBase(base);
                if(secret.isBlank())throw new IllegalArgumentException("API 토큰을 입력해줘.");
                database.saveCanvasSettings(account,base,secret);
                message("Canvas API 설정을 현재 로그인 계정에 저장했어. 연결 테스트 없이 저장했으며, 실제 API 조회 시 인증 상태를 확인해.");
            } catch(Exception ex){ message("저장하지 못했어: "+ex.getMessage()); }
            finally { java.util.Arrays.fill(token.getPassword(),'\0'); }
        } else if(choice==1){
            int confirm=JOptionPane.showConfirmDialog(this,"현재 로그인한 계정의 Canvas API 설정만 삭제할까?","Canvas 설정 삭제",JOptionPane.YES_NO_OPTION);
            if(confirm==JOptionPane.YES_OPTION)try{database.deleteCanvasSettings(account);message("이 계정의 Canvas API 설정을 삭제했어.");}catch(Exception ex){message("삭제 실패: "+ex.getMessage());}
        }
    }

    private void showCanvasHelpWizard(){
        final String[] titles={"2단계 · Canvas 계정 설정 열기","3단계 · 액세스 토큰 생성","4단계 · SmartAcademic에 입력","5단계 · 저장 완료 및 사용"};
        final String[] bodies={
            "① 웹 브라우저에서 학교 Canvas에 접속해.\n\nhttps://canvas.sunmoon.ac.kr\n\n② 학교 계정으로 로그인해.\n③ 우측 상단 프로필 또는 계정 메뉴를 열고 ‘설정(Settings)’으로 이동해.\n\n메뉴 이름과 위치는 학교 Canvas 화면 구성에 따라 다를 수 있어.",
            "① 설정 화면에서 ‘승인된 통합’, ‘Approved Integrations’ 또는 ‘New Access Token’과 비슷한 항목이 있는지 찾아봐.\n② 새 토큰 생성 메뉴가 보이면 용도를 알아볼 수 있도록 SmartAcademic이라고 설명을 입력해.\n③ 만료일을 설정할 수 있다면 사용 기간에 맞게 선택하고 토큰을 생성해.\n④ 생성된 토큰은 화면에서 다시 확인하지 못할 수 있으니 즉시 복사해.\n\n주의: 학교 정책으로 토큰 생성 메뉴가 비활성화되어 있거나 보이지 않을 수 있어. 이 경우 LMS 담당자에게 학생용 Canvas API 토큰 발급 가능 여부를 문의해야 해.",
            "① 이 창으로 돌아와 ‘학교 Canvas 주소’에 https://canvas.sunmoon.ac.kr 을 입력해.\n② ‘개인 API 토큰’ 칸에 방금 복사한 토큰을 붙여 넣어.\n③ ‘저장하고 닫기’를 누르면 현재 로그인한 SmartAcademic 계정에 저장돼.\n\nAPI 연결 테스트를 별도로 통과해야 저장되는 방식은 아니야. 주소 형식과 토큰 입력 여부만 확인해 저장해.",
            "설정은 현재 로그인한 사용자 계정에 연결되어 저장돼. 다른 사용자가 로그인하면 그 사용자의 Canvas 설정을 별도로 불러와.\n\n과목 또는 과제를 가져올 때 저장된 설정을 자동으로 사용해. 토큰이 만료됐거나 학교에서 API 접근을 제한하면 실제 조회 시 인증 오류가 표시될 수 있어.\n\n토큰을 바꾸거나 폐기했다면 Canvas에서 새 토큰을 발급하고 이 화면에서 다시 저장해. 공용 PC에서는 로그아웃하고, 토큰을 다른 사람과 공유하지 마."
        };
        JDialog dialog=new JDialog(this,"Canvas API 설정 도움말",true);
        dialog.setSize(620,390);dialog.setLocationRelativeTo(this);dialog.setLayout(new BorderLayout(12,12));
        JLabel heading=new JLabel(titles[0]);heading.setFont(new Font(FONT_FAMILY,Font.BOLD,18));heading.setBorder(new EmptyBorder(18,20,4,20));
        JTextArea contentText=new JTextArea(bodies[0]);contentText.setEditable(false);contentText.setLineWrap(true);contentText.setWrapStyleWord(true);contentText.setFont(REG);contentText.setBackground(new Color(248,250,252));contentText.setBorder(new EmptyBorder(16,16,16,16));
        JLabel progress=new JLabel("2 / 5 단계",SwingConstants.CENTER);progress.setForeground(MUTED);
        JButton previous=new JButton("이전"),next=new JButton("다음"),close=new JButton("닫기");
        JPanel center=new JPanel(new BorderLayout(8,8));center.setBorder(new EmptyBorder(0,20,0,20));center.add(contentText,BorderLayout.CENTER);center.add(progress,BorderLayout.SOUTH);
        JPanel footer=new JPanel(new FlowLayout(FlowLayout.RIGHT));footer.add(previous);footer.add(next);footer.add(close);
        dialog.add(heading,BorderLayout.NORTH);dialog.add(center,BorderLayout.CENTER);dialog.add(footer,BorderLayout.SOUTH);
        final int[] step={0};
        Runnable update=()->{heading.setText(titles[step[0]]);contentText.setText(bodies[step[0]]);contentText.setCaretPosition(0);progress.setText((step[0]+2)+" / 5 단계");previous.setEnabled(step[0]>0);next.setText(step[0]==titles.length-1?"완료":"다음");};
        previous.addActionListener(e->{if(step[0]>0){step[0]--;update.run();}});
        next.addActionListener(e->{if(step[0]<titles.length-1){step[0]++;update.run();}else dialog.dispose();});
        close.addActionListener(e->dialog.dispose());update.run();dialog.setVisible(true);
    }

    private <T> List<T> showCanvasCheckboxSelection(List<T> items, java.util.function.Function<T,String> label, String title) {
        JPanel rows = new JPanel();
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        rows.setBorder(new EmptyBorder(8, 10, 8, 10));
        List<JCheckBox> checks = new ArrayList<>();
        for (T item : items) {
            JCheckBox check = new JCheckBox(label.apply(item), true);
            check.setFont(REG);
            check.setAlignmentX(Component.LEFT_ALIGNMENT);
            checks.add(check);
            rows.add(check);
            rows.add(Box.createVerticalStrut(5));
        }
        JScrollPane scroll = new JScrollPane(rows);
        scroll.setPreferredSize(new Dimension(520, Math.min(390, Math.max(120, items.size() * 34 + 20))));
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JLabel hint = new JLabel("가져올 항목의 체크박스만 선택해줘. 체크된 항목만 저장돼.");
        hint.setBorder(new EmptyBorder(0, 4, 4, 4));
        panel.add(hint, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton all = new JButton("전체 선택"), none = new JButton("전체 해제");
        all.addActionListener(e -> checks.forEach(c -> c.setSelected(true)));
        none.addActionListener(e -> checks.forEach(c -> c.setSelected(false)));
        controls.add(all); controls.add(none);
        panel.add(controls, BorderLayout.SOUTH);
        if (JOptionPane.showConfirmDialog(this, panel, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION)
            return Collections.emptyList();
        List<T> selected = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) if (checks.get(i).isSelected()) selected.add(items.get(i));
        return selected;
    }


    private void openSubjectHub(String subjectId) {
        Subject subject = findSubject(subjectId);
        if (subject == null) return;
        // Canvas integration is intentionally limited to the course announcement board.
        showCanvasAnnouncements(subject);
    }

    private ClientDataStore.CanvasSettings requireCanvasSettings(Subject subject) {
        if(!"CANVAS".equals(subject.getExternalProvider()) || subject.getExternalCourseId()==null) {
            message("이 과목은 Canvas와 연결되어 있지 않아. Canvas 과목 가져오기로 등록한 과목에서 사용할 수 있어.");
            return null;
        }
        try {
            ClientDataStore.CanvasSettings settings=database.loadCanvasSettings(account);
            if(settings.baseUrl==null||settings.baseUrl.isBlank()||settings.token==null||settings.token.isBlank()) {
                message("Canvas 설정에서 학교 주소와 API 토큰을 먼저 저장해줘.");
                return null;
            }
            return settings;
        } catch(Exception ex) { message("Canvas 설정을 불러오지 못했어: "+ex.getMessage()); return null; }
    }

    private void showCanvasAnnouncements(Subject subject) {
        ClientDataStore.CanvasSettings settings=requireCanvasSettings(subject); if(settings==null)return;
        JDialog dialog=new JDialog(this,subject.getName()+" · 공지사항",true);
        dialog.setSize(850,560); dialog.setLocationRelativeTo(this);
        DefaultListModel<CanvasApiService.CanvasAnnouncement> model=new DefaultListModel<>();
        JList<CanvasApiService.CanvasAnnouncement> list=new JList<>(model);
        list.setFont(REG); list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JTextPane detail=new JTextPane(); detail.setContentType("text/html"); detail.setEditable(false);
        JSplitPane split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,new JScrollPane(list),new JScrollPane(detail)); split.setResizeWeight(.42);
        JButton refresh=secondary("새로고침"), close=secondary("닫기");
        JPanel bottom=new JPanel(new FlowLayout(FlowLayout.RIGHT)); bottom.add(refresh); bottom.add(close);
        dialog.add(split,BorderLayout.CENTER); dialog.add(bottom,BorderLayout.SOUTH);
        list.addListSelectionListener(e->{if(!e.getValueIsAdjusting()){CanvasApiService.CanvasAnnouncement a=list.getSelectedValue();if(a!=null)detail.setText("<html><body style='font-family:Malgun Gothic;padding:12px'><h2>"+html(a.title)+"</h2><p style='color:#64748b'>"+html(a.postedAt==null?"":a.postedAt)+" · "+html(a.author)+"</p><hr>"+safeCanvasHtml(a.message)+"</body></html>");}});
        Runnable load=()->{
            refresh.setEnabled(false); model.clear(); detail.setText("공지사항을 불러오는 중...");
            new SwingWorker<List<CanvasApiService.CanvasAnnouncement>,Void>(){
                protected List<CanvasApiService.CanvasAnnouncement> doInBackground() throws Exception {return canvasApi.fetchAnnouncements(settings.baseUrl,settings.token,subject.getExternalCourseId());}
                protected void done(){refresh.setEnabled(true);try{List<CanvasApiService.CanvasAnnouncement> items=get();for(var item:items)model.addElement(item);if(items.isEmpty())detail.setText("표시할 공지사항이 없어.");}catch(Exception ex){Throwable c=ex.getCause()==null?ex:ex.getCause();detail.setText("공지사항을 불러오지 못했어.<br>"+html(String.valueOf(c.getMessage())));}}
            }.execute();
        };
        refresh.addActionListener(e->load.run()); close.addActionListener(e->dialog.dispose());
        load.run(); dialog.setVisible(true);
    }

    private String html(String value) {
        if(value==null)return "";
        return value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");
    }
    private String safeCanvasHtml(String value) {
        if(value==null)return "";
        // Canvas 공지 본문은 HTML 형식이므로 스크립트 및 외부 프레임을 제거하고 기본 서식만 표시해.
        return value.replaceAll("(?is)<script[^>]*>.*?</script>","")
                .replaceAll("(?is)<iframe[^>]*>.*?</iframe>","")
                .replaceAll("(?i) on[a-z]+\\s*=\\s*(['\"]).*?\\1","")
                .replaceAll("(?i)javascript:","");
    }

    private void importCanvasCourses(){
        ClientDataStore.CanvasSettings settings;
        try {
            settings = database.loadCanvasSettings(account);
        } catch(Exception ex) {
            message("Canvas 설정을 불러오지 못했어: " + ex.getMessage());
            return;
        }
        if(settings.baseUrl == null || settings.baseUrl.isBlank()
                || settings.token == null || settings.token.isBlank()) {
            showCanvasSettings();
            return;
        }

        final String base = settings.baseUrl;
        final String token = settings.token;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<List<CanvasApiService.CanvasCourse>,Void>() {
            @Override
            protected List<CanvasApiService.CanvasCourse> doInBackground() throws Exception {
                return canvasApi.fetchCourses(base, token);
            }
            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    List<CanvasApiService.CanvasCourse> courses = get();
                    if(courses.isEmpty()) {
                        message("Canvas에서 가져올 수 있는 활성 과목이 없어. LMS 수강 상태와 API 권한을 확인해줘.");
                        return;
                    }
                    selectCanvasCourses(courses);
                } catch(Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    message("Canvas 과목 조회 실패: " + (cause.getMessage() == null ? cause.toString() : cause.getMessage()));
                }
            }
        }.execute();
    }

    private void selectCanvasCourses(List<CanvasApiService.CanvasCourse> courses){
        if (courses == null || courses.isEmpty()) { message("가져올 수 있는 Canvas 과목이 없어."); return; }
        List<CanvasApiService.CanvasCourse> selected = showCanvasCheckboxSelection(courses,
                c -> c.name + (c.code == null ? "" : " [" + c.code + "]") + " · ID " + c.id,
                "저장할 Canvas 과목 선택");
        if (selected.isEmpty()) { message("선택된 과목이 없어. 과목을 체크한 뒤 다시 시도해줘."); return; }
        int added=0,skipped=0;
        for(CanvasApiService.CanvasCourse c:selected){
            boolean exists=data.subjects.stream().anyMatch(x->"CANVAS".equals(x.getExternalProvider())&&c.id.equals(x.getExternalCourseId()));
            if(exists){skipped++;continue;}
            Subject sub=new Subject(UUID.randomUUID().toString(),c.name,c.teacher==null?"":c.teacher,3);
            sub.setExternalIdentity("CANVAS",c.id);data.subjects.add(sub);added++;
        }
        if(added>0){saveData();showPage("subjects");}
        message("Canvas 과목 저장 완료 · 추가 "+added+"개 / 중복 "+skipped+"개");
    }

    private void importCanvasAssignments(){
        List<Subject> linked=data.subjects.stream().filter(x->"CANVAS".equals(x.getExternalProvider())&&x.getExternalCourseId()!=null).toList();
        if(linked.isEmpty()){message("먼저 Canvas 과목을 가져와줘.");return;}
        List<Subject> selected=showCanvasCheckboxSelection(linked,
                x -> x.getName() + " · 과제 가져오기", "과제를 가져올 과목 선택");
        if(selected.isEmpty()){message("선택된 과목이 없어. 과목을 체크한 뒤 다시 시도해줘.");return;}
        String base,token;
        try { ClientDataStore.CanvasSettings settings=database.loadCanvasSettings(account); base=settings.baseUrl; token=settings.token; }
        catch(Exception ex){message("Canvas 설정을 불러오지 못했어: "+ex.getMessage());return;}
        if(base.isBlank()||token.isBlank()){message("Canvas 연결 설정을 먼저 완료해줘.");return;}

        // 기본값은 전체 과제 가져오기이며, 체크한 경우에만 마감일이 지난 과제를 제외함.
        JCheckBox excludeOverdue = new JCheckBox("마감일이 지난 과제는 불러오지 않기", false);
        JPanel importOptions = new JPanel(new BorderLayout(8,8));
        importOptions.add(new JLabel("Canvas 과제 가져오기 옵션"), BorderLayout.NORTH);
        importOptions.add(excludeOverdue, BorderLayout.CENTER);
        if(JOptionPane.showConfirmDialog(this, importOptions, "과제 가져오기",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        boolean skipOverdue = excludeOverdue.isSelected();

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<Map<Subject,List<CanvasApiService.CanvasAssignment>>,Void>(){
            protected Map<Subject,List<CanvasApiService.CanvasAssignment>> doInBackground() throws Exception {
                Map<Subject,List<CanvasApiService.CanvasAssignment>> result=new LinkedHashMap<>();
                for(Subject subject:selected) result.put(subject,canvasApi.fetchAssignments(base,token,subject.getExternalCourseId()));
                return result;
            }
            protected void done(){
                setCursor(Cursor.getDefaultCursor());
                try {
                    Map<Subject,List<CanvasApiService.CanvasAssignment>> result=get(); int added=0,skipped=0,withoutDue=0;
                    for(Map.Entry<Subject,List<CanvasApiService.CanvasAssignment>> entry:result.entrySet()){
                        Subject subject=entry.getKey();
                        for(CanvasApiService.CanvasAssignment a:entry.getValue()){
                            if(a.dueDate==null){withoutDue++;continue;}
                            LocalDate due;
                            try { due=LocalDate.parse(a.dueDate); } catch(Exception invalidDate) { withoutDue++; continue; }
                            if(skipOverdue && due.isBefore(LocalDate.now())) { skipped++; continue; }
                            boolean exists=data.assignments.stream().anyMatch(x->"CANVAS".equals(x.getExternalProvider())&&a.id.equals(x.getExternalAssignmentId()));
                            if(exists){skipped++;continue;}
                            try { Assignment item=new Assignment(UUID.randomUUID().toString(),subject.getId(),a.name,LocalDate.parse(a.dueDate)); item.setExternalIdentity("CANVAS",a.id); data.assignments.add(item); added++; }
                            catch(Exception ignored){}
                        }
                    }
                    if(added>0){saveData();showPage("assignments");}
                    message("Canvas 과제 가져오기 완료 · 선택 과목 "+selected.size()+"개\n추가 "+added+"개 / 중복 "+skipped+"개 / 마감일 없음 "+withoutDue+"개");
                } catch(Exception ex){Throwable c=ex.getCause()==null?ex:ex.getCause();message("Canvas 과제 조회 실패: "+c.getMessage());}
            }
        }.execute();
    }

    private void addSubject() {
        JTextField name=input(""),prof=input(""),credits=input("3");
        JPanel f=form("과목명",name,"담당 교수",prof,"학점",credits);
        if(confirmForm(f,"과목 추가")==JOptionPane.OK_OPTION)try{
            String n=name.getText().trim();int c=Integer.parseInt(credits.getText().trim());
            if(n.isEmpty())throw new IllegalArgumentException("과목명을 입력해줘.");
            if(c<1||c>6)throw new IllegalArgumentException("학점은 1~6 사이로 입력해줘.");
            if(data.subjects.stream().anyMatch(x->x.getName().equalsIgnoreCase(n)))throw new IllegalArgumentException("같은 이름의 과목이 이미 있어.");
            data.subjects.add(new Subject(UUID.randomUUID().toString(),n,prof.getText().trim(),c));saveData();refreshAll();
        }catch(Exception ex){message(ex.getMessage()==null?"입력값을 확인해줘.":ex.getMessage());}
    }

    private void addAssignment() {
        if(data.subjects.isEmpty()){message("먼저 과목을 등록해줘.");return;}
        JComboBox<Subject> subject=new JComboBox<>(data.subjects.toArray(new Subject[0]));
        JTextField title=input(""),date=input(LocalDate.now().plusDays(3).format(DATE)),tasks=input("요구사항 정리, 구현, 테스트");
        JPanel f=form("과목",subject,"과제명",title,"마감일 (yyyy-MM-dd)",date,"세부 작업 (쉼표 구분)",tasks);
        if(confirmForm(f,"과제 추가")==JOptionPane.OK_OPTION)try{
            Subject selected=(Subject)subject.getSelectedItem();String n=title.getText().trim();
            if(selected==null||n.isEmpty())throw new IllegalArgumentException("과목과 과제명을 입력해줘.");
            LocalDate due=LocalDate.parse(date.getText().trim());
            Assignment a=new Assignment(UUID.randomUUID().toString(),selected.getId(),n,due);
            Set<String> seen=new HashSet<>();for(String x:tasks.getText().split(",")){String v=x.trim();if(!v.isEmpty()&&seen.add(v))a.addTask(new Task(v,false));}
            if(a.getTasks().isEmpty())throw new IllegalArgumentException("세부 작업을 한 개 이상 입력해줘.");
            data.assignments.add(a);saveData();refreshAll();
        }catch(Exception ex){message(ex.getMessage()==null?"입력값을 확인해줘.":ex.getMessage());}
    }

    private void addExam() {
        if(data.subjects.isEmpty()){message("먼저 과목을 등록해줘.");return;}
        JComboBox<Subject> subject=new JComboBox<>(data.subjects.toArray(new Subject[0]));
        JTextField title=input(""),date=input(LocalDate.now().plusDays(7).format(DATE)),scope=input("");
        JPanel f=form("과목",subject,"시험명",title,"시험일 (yyyy-MM-dd)",date,"시험 범위",scope);
        if(confirmForm(f,"시험 추가")==JOptionPane.OK_OPTION)try{
            Subject selected=(Subject)subject.getSelectedItem();String n=title.getText().trim();
            if(selected==null||n.isEmpty())throw new IllegalArgumentException("과목과 시험명을 입력해줘.");
            data.exams.add(new Exam(selected.getId(),n,LocalDate.parse(date.getText().trim()),scope.getText().trim()));saveData();refreshAll();
        }catch(Exception ex){message(ex.getMessage()==null?"입력값을 확인해줘.":ex.getMessage());}
    }

    private JPanel form(Object... pairs) {
        JPanel p=new JPanel(new GridLayout(0,2,10,12));p.setBackground(Color.WHITE);p.setBorder(new EmptyBorder(18,18,18,18));
        for(int i=0;i<pairs.length;i+=2){JLabel l=new JLabel(String.valueOf(pairs[i]));l.setFont(MED);l.setForeground(TEXT);p.add(l);p.add((Component)pairs[i+1]);}
        return p;
    }
    private int confirmForm(JPanel p,String title){return JOptionPane.showConfirmDialog(this,p,title,JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);}
    private JTextField input(String value){JTextField f=new JTextField(value);f.setFont(REG);f.setForeground(TEXT);f.setCaretColor(TEXT);f.setBackground(Color.WHITE);f.setBorder(new CompoundBorder(new LineBorder(new Color(203,213,225)),new EmptyBorder(8,10,8,10)));f.setPreferredSize(new Dimension(220,38));return f;}


    private void refreshSubjectTable() {
        if(subjectModel==null)return;subjectModel.setRowCount(0);
        String q=subjectSearch==null?"":subjectSearch.getText().trim().toLowerCase();
        for(Subject s:data.subjects)if((s.getName()+" "+s.getProfessor()).toLowerCase().contains(q))
            subjectModel.addRow(new Object[]{s.getName(),s.getProfessor(),s.getCredits(),s.getId(),Boolean.FALSE,""});
    }
    private void refreshAssignmentTable() {
        if(assignmentModel==null)return;assignmentModel.setRowCount(0);
        String q=assignmentSearch==null?"":assignmentSearch.getText().trim().toLowerCase();
        String sf=subjectFilter==null?"전체 과목":String.valueOf(subjectFilter.getSelectedItem());
        String st=assignmentStatusFilter==null?"전체 상태":String.valueOf(assignmentStatusFilter.getSelectedItem());
        LocalDate today=LocalDate.now();
        for(Assignment a:data.assignments.stream().sorted(Comparator.comparing(Assignment::getDueDate)).collect(Collectors.toList())){Subject sub=findSubject(a.getSubjectId());String sn=sub==null?"(과목 없음)":sub.getName();String status=status(a);
            if("upcoming".equals(profileSettings.deadlineDisplay)&&a.getDueDate().isBefore(today))continue;
            if("urgent".equals(profileSettings.deadlineDisplay)&&a.getDueDate().isBefore(today.minusDays(7)))continue;
            if(!(a.getTitle()+" "+sn).toLowerCase().contains(q))continue;if(!"전체 과목".equals(sf)&&!sf.equals(sn))continue;
            String progressState = assignmentProgressState(a, today);
            if(!"전체".equals(st) && !st.equals(progressState)) continue;
            assignmentModel.addRow(new Object[]{sn,a.getTitle(),a.getDueDate(),a.getProgressPercent()+"%",progressState,a.getId(),Boolean.FALSE,""});}
    }
    private void refreshExamTable() {
        if(examModel==null)return;examModel.setRowCount(0);
        String q=examSearch==null?"":examSearch.getText().trim().toLowerCase();
        String sf=examSubjectFilter==null?"전체 과목":String.valueOf(examSubjectFilter.getSelectedItem());
        for(Exam e:data.exams.stream().sorted(Comparator.comparing(Exam::getExamDate)).collect(Collectors.toList())){Subject sub=findSubject(e.getSubjectId());String sn=sub==null?"(과목 없음)":sub.getName();
            if(!(e.getTitle()+" "+e.getScope()).toLowerCase().contains(q))continue;if(!"전체 과목".equals(sf)&&!sf.equals(sn))continue;
            examModel.addRow(new Object[]{sn,e.getTitle(),e.getExamDate(),e.getScope(),String.valueOf(data.exams.indexOf(e)),Boolean.FALSE,""});}
    }

    private void installRowMenu(JTable table,String kind) {
        table.addMouseListener(new MouseAdapter(){
            private void maybe(MouseEvent e){
                int row=table.rowAtPoint(e.getPoint());
                int col=table.columnAtPoint(e.getPoint());
                if(row<0)return;
                table.setRowSelectionInterval(row,row);
                boolean overflow=col==table.getColumnCount()-1;
                if(overflow || SwingUtilities.isRightMouseButton(e)) {
                    showRowPopup(table,kind,row,e.getX(),e.getY());
                    return;
                }
                if("subject".equals(kind) && SwingUtilities.isLeftMouseButton(e) && e.getClickCount()==2) {
                    int modelRow=table.convertRowIndexToModel(row);
                    String subjectId=String.valueOf(subjectModel.getValueAt(modelRow,3));
                    openSubjectHub(subjectId);
                    return;
                }
                if(e.getClickCount()==2) {
                    showRowPopup(table,kind,row,e.getX(),e.getY());
                }
            }
            public void mousePressed(MouseEvent e){maybe(e);}
            public void mouseReleased(MouseEvent e){if(e.isPopupTrigger())maybe(e);}
        });
        table.getColumnModel().getColumn(table.getColumnCount()-1).setPreferredWidth(44);
        table.getColumnModel().getColumn(table.getColumnCount()-1).setMaxWidth(54);
        table.getColumnModel().getColumn(table.getColumnCount()-1).setMinWidth(44);
    }

    private void showRowPopup(JTable table,String kind,int row,int x,int y) {
        JPopupMenu menu=new JPopupMenu();
        JMenuItem view=new JMenuItem("상세 보기");view.addActionListener(e->showDetails(kind,row));
        JMenuItem edit=new JMenuItem("수정");edit.addActionListener(e->editRow(kind,row));
        if("assignment".equals(kind)){
            JMenuItem tasks=new JMenuItem("세부 작업 관리");
            tasks.addActionListener(e->{
                Assignment a=findAssignment(String.valueOf(assignmentModel.getValueAt(row,5)));
                if(a!=null)manageTasks(a);
            });
            menu.add(tasks);
        }
        JMenuItem delete=new JMenuItem("삭제");delete.addActionListener(e->deleteRow(kind,row));
        menu.add(view);menu.add(edit);menu.add(delete);menu.show(table,x,y);
    }

    private void showDetails(String kind,int row) {
        if("subject".equals(kind)){String id=String.valueOf(subjectModel.getValueAt(row,3));Subject s=findSubject(id);if(s!=null)message("과목: "+s.getName()+"\n담당 교수: "+s.getProfessor()+"\n학점: "+s.getCredits());}
        else if("assignment".equals(kind)){Assignment a=findAssignment(String.valueOf(assignmentModel.getValueAt(row,5)));if(a!=null)message("과제: "+a.getTitle()+"\n마감일: "+a.getDueDate()+"\n진행률: "+a.getProgressPercent()+"%\n남은 작업: "+a.getRemainingTaskCount());}
        else {int idx=Integer.parseInt(String.valueOf(examModel.getValueAt(row,4)));if(idx>=0&&idx<data.exams.size()){Exam e=data.exams.get(idx);message("시험: "+e.getTitle()+"\n시험일: "+e.getExamDate()+"\n범위: "+e.getScope());}}
    }

    private void editRow(String kind,int row) {
        if("subject".equals(kind)){String id=String.valueOf(subjectModel.getValueAt(row,3));Subject old=findSubject(id);if(old==null)return;
            JTextField n=input(old.getName()),p=input(old.getProfessor()),c=input(String.valueOf(old.getCredits()));JPanel f=form("과목명",n,"담당 교수",p,"학점",c);
            if(confirmForm(f,"과목 수정")==JOptionPane.OK_OPTION)try{int credit=Integer.parseInt(c.getText().trim());if(n.getText().trim().isEmpty()||credit<1||credit>6)throw new IllegalArgumentException("과목명과 1~6 학점을 확인해줘.");if(data.subjects.stream().anyMatch(x->!x.getId().equals(id)&&x.getName().equalsIgnoreCase(n.getText().trim())))throw new IllegalArgumentException("같은 이름의 과목이 이미 있습니다.");Subject updated=new Subject(id,n.getText().trim(),p.getText().trim(),credit);if(old.getExternalProvider()!=null&&old.getExternalCourseId()!=null)updated.setExternalIdentity(old.getExternalProvider(),old.getExternalCourseId());replaceSubject(updated);saveData();refreshAll();}catch(Exception ex){message(ex.getMessage());}
        } else if("assignment".equals(kind)){Assignment old=findAssignment(String.valueOf(assignmentModel.getValueAt(row,5)));if(old==null)return;
            JComboBox<Subject> sub=new JComboBox<>(data.subjects.toArray(new Subject[0]));for(int i=0;i<sub.getItemCount();i++)if(sub.getItemAt(i).getId().equals(old.getSubjectId()))sub.setSelectedIndex(i);
            JTextField n=input(old.getTitle()),d=input(old.getDueDate().format(DATE));JPanel f=form("과목",sub,"과제명",n,"마감일",d);
            if(confirmForm(f,"과제 수정")==JOptionPane.OK_OPTION)try{if(n.getText().trim().isEmpty())throw new IllegalArgumentException("과제명을 입력하세요.");Subject selected=(Subject)sub.getSelectedItem();Assignment updated=new Assignment(old.getId(),selected.getId(),n.getText().trim(),LocalDate.parse(d.getText().trim()));for(Task t:old.getTasks())updated.addTask(new Task(t.getTitle(),t.isCompleted()));if(old.getExternalProvider()!=null&&old.getExternalAssignmentId()!=null)updated.setExternalIdentity(old.getExternalProvider(),old.getExternalAssignmentId());replaceAssignment(updated);saveData();refreshAll();}catch(Exception ex){message(ex.getMessage());}
        } else {int idx=Integer.parseInt(String.valueOf(examModel.getValueAt(row,4)));if(idx<0||idx>=data.exams.size())return;Exam old=data.exams.get(idx);
            JComboBox<Subject> sub=new JComboBox<>(data.subjects.toArray(new Subject[0]));for(int i=0;i<sub.getItemCount();i++)if(sub.getItemAt(i).getId().equals(old.getSubjectId()))sub.setSelectedIndex(i);
            JTextField n=input(old.getTitle()),d=input(old.getExamDate().format(DATE)),sc=input(old.getScope());JPanel f=form("과목",sub,"시험명",n,"시험일",d,"시험 범위",sc);
            if(confirmForm(f,"시험 수정")==JOptionPane.OK_OPTION)try{if(n.getText().trim().isEmpty())throw new IllegalArgumentException("시험명을 입력하세요.");Subject selected=(Subject)sub.getSelectedItem();data.exams.set(idx,new Exam(selected.getId(),n.getText().trim(),LocalDate.parse(d.getText().trim()),sc.getText().trim()));saveData();refreshAll();}catch(Exception ex){message(ex.getMessage());}
        }
    }

    private void deleteSelectedRows(String kind) {
        JTable table = "subject".equals(kind) ? subjectTable : ("exam".equals(kind) ? examTable : assignmentTable);
        if (table == null) return;
        List<String> ids = new ArrayList<>();
        if ("subject".equals(kind)) {
            for (int row=0; row<subjectModel.getRowCount(); row++)
                if (Boolean.TRUE.equals(subjectModel.getValueAt(row,4)))
                    ids.add(String.valueOf(subjectModel.getValueAt(row,3)));
        } else if ("assignment".equals(kind)) {
            for (int row=0; row<assignmentModel.getRowCount(); row++)
                if (Boolean.TRUE.equals(assignmentModel.getValueAt(row,6)))
                    ids.add(String.valueOf(assignmentModel.getValueAt(row,5)));
        } else if ("exam".equals(kind)) {
            for (int row=0; row<examModel.getRowCount(); row++)
                if (Boolean.TRUE.equals(examModel.getValueAt(row,5)))
                    ids.add(String.valueOf(examModel.getValueAt(row,4)));
        }
        if (ids.isEmpty()) {
            message("삭제할 항목의 오른쪽 체크박스를 선택해줘.");
            return;
        }
        String prompt;
        if ("subject".equals(kind)) {
            long linkedAssignments = data.assignments.stream().filter(a -> ids.contains(a.getSubjectId())).count();
            long linkedExams = data.exams.stream().filter(e -> ids.contains(e.getSubjectId())).count();
            prompt = "선택한 과목 " + ids.size() + "개를 삭제할까?\n연결된 과제 " + linkedAssignments + "개와 시험 " + linkedExams + "개도 함께 삭제돼.";
        } else if ("assignment".equals(kind)) {
            prompt = "선택한 과제 " + ids.size() + "개를 삭제할까?";
        } else {
            prompt = "선택한 시험 " + ids.size() + "개를 삭제할까?";
        }
        if (JOptionPane.showConfirmDialog(this, prompt, "선택 항목 삭제", JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        if ("subject".equals(kind)) {
            data.subjects.removeIf(subject -> ids.contains(subject.getId()));
            data.assignments.removeIf(a -> ids.contains(a.getSubjectId()));
            data.exams.removeIf(e -> ids.contains(e.getSubjectId()));
        } else if ("assignment".equals(kind)) {
            data.assignments.removeIf(a -> ids.contains(a.getId()));
        } else {
            List<Integer> indexes = ids.stream().map(Integer::parseInt).sorted(Comparator.reverseOrder()).collect(Collectors.toList());
            for (int index : indexes) if (index >= 0 && index < data.exams.size()) data.exams.remove(index);
        }
        saveData();
        refreshAll();
        message("선택한 " + ids.size() + "개 항목을 삭제했어.");
    }

    private void deleteRow(String kind,int row) {
        if(JOptionPane.showConfirmDialog(this,"선택한 항목을 삭제할까?","삭제 확인",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE)!=JOptionPane.YES_OPTION)return;
        if("subject".equals(kind)){String id=String.valueOf(subjectModel.getValueAt(row,3));data.subjects.removeIf(s->s.getId().equals(id));data.assignments.removeIf(a->a.getSubjectId().equals(id));data.exams.removeIf(e->e.getSubjectId().equals(id));}
        else if("assignment".equals(kind)){String id=String.valueOf(assignmentModel.getValueAt(row,5));data.assignments.removeIf(a->a.getId().equals(id));}
        else {int idx=Integer.parseInt(String.valueOf(examModel.getValueAt(row,4)));if(idx>=0&&idx<data.exams.size())data.exams.remove(idx);}
        saveData();refreshAll();
    }

    /** Manage task creation, editing, deletion and completion in one dialog. */
    private void manageTasks(Assignment assignment) {
        DefaultTableModel taskModel = new DefaultTableModel(new Object[]{"완료", "세부 작업"}, 0) {
            @Override public Class<?> getColumnClass(int column) { return column == 0 ? Boolean.class : String.class; }
            @Override public boolean isCellEditable(int row, int column) { return true; }
        };
        for (Task task : assignment.getTasks()) taskModel.addRow(new Object[]{task.isCompleted(), task.getTitle()});
        JTable table = new JTable(taskModel);
        table.setRowHeight(30);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton add = new JButton("+ 작업 추가");
        JButton remove = new JButton("선택 작업 삭제");
        add.addActionListener(e -> taskModel.addRow(new Object[]{false, ""}));
        remove.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0) taskModel.removeRow(table.convertRowIndexToModel(row));
        });
        actions.add(add); actions.add(remove);
        JPanel editor = new JPanel(new BorderLayout(0, 8));
        editor.add(new JLabel("작업명을 수정하고 완료 여부를 체크하세요."), BorderLayout.NORTH);
        editor.add(new JScrollPane(table), BorderLayout.CENTER);
        editor.add(actions, BorderLayout.SOUTH);
        editor.setPreferredSize(new Dimension(540, 350));
        if (confirmForm(editor, "세부 작업 관리 · " + assignment.getTitle()) != JOptionPane.OK_OPTION) return;
        if (table.isEditing()) table.getCellEditor().stopCellEditing();
        List<Task> updated = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (int i = 0; i < taskModel.getRowCount(); i++) {
            String name = String.valueOf(taskModel.getValueAt(i, 1)).trim();
            if (name.isEmpty()) { message("빈 작업명이 있습니다. 다시 확인하세요."); return; }
            if (!names.add(name.toLowerCase(Locale.ROOT))) { message("중복된 작업명: " + name); return; }
            updated.add(new Task(name, Boolean.TRUE.equals(taskModel.getValueAt(i, 0))));
        }
        assignment.getTasks().clear();
        assignment.getTasks().addAll(updated);
        saveData(); refreshAll();
    }

    private void refreshAll() {
        refreshSubjectTable();refreshAssignmentTable();refreshExamTable();
        if("dashboard".equals(currentPage)||"calendar".equals(currentPage))showPage(currentPage);
        else updateDashboardCards();
    }

    private void updateDashboardCards() {
        if(totalSubjects!=null)totalSubjects.setText(String.valueOf(data.subjects.size()));
        if(totalAssignments!=null)totalAssignments.setText(String.valueOf(data.assignments.size()));
        if(completedAssignments!=null)completedAssignments.setText(String.valueOf(countCompleted()));
        if(riskAssignments!=null)riskAssignments.setText(String.valueOf(countConcern()));
    }

    private long countCompleted(){return data.assignments.stream().filter(a->!a.getTasks().isEmpty()&&a.getRemainingTaskCount()==0).count();}
    private long countConcern(){return data.assignments.stream().filter(a->isConcern(status(a))).count();}
    private String status(Assignment a){return riskService.analyze(a,LocalDate.now());}

    /**
     * 과제 진행상황은 완료 여부와 마감일을 기준으로 별도 판정함.
     * 마감일이 지났다는 이유만으로 완료 처리하지 않음.
     */
    private String assignmentProgressState(Assignment a, LocalDate today) {
        if (a.getProgressPercent() >= 100) return "완료";
        if (a.getDueDate().isBefore(today)) return "마감 지남";
        return "진행 중";
    }
    private boolean isConcern(String s){return "주의".equals(s)||"위험".equals(s)||"마감 지남".equals(s);}
    private Assignment findAssignment(String id){for(Assignment a:data.assignments)if(a.getId().equals(id))return a;return null;}
    private Subject findSubject(String id){for(Subject s:data.subjects)if(s.getId().equals(id))return s;return null;}
    private void replaceSubject(Subject updated){for(int i=0;i<data.subjects.size();i++)if(data.subjects.get(i).getId().equals(updated.getId())){data.subjects.set(i,updated);return;}}
    private void replaceAssignment(Assignment updated){for(int i=0;i<data.assignments.size();i++)if(data.assignments.get(i).getId().equals(updated.getId())){data.assignments.set(i,updated);return;}}

    private DefaultTableModel readOnlyModel(String...cols){return new DefaultTableModel(cols,0){public boolean isCellEditable(int r,int c){return false;}};}
    private JTable styledTable(DefaultTableModel m) {
        JTable t=new JTable(m);t.setRowHeight(50);t.setFont(REG);t.setForeground(TEXT);t.setBackground(Color.WHITE);
        t.setSelectionBackground(new Color(219,234,254));t.setSelectionForeground(TEXT);t.setGridColor(LINE);
        t.setShowVerticalLines(false);t.setFillsViewportHeight(true);t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JTableHeader h=t.getTableHeader();h.setFont(MED);h.setForeground(TEXT);h.setBackground(new Color(241,245,249));h.setPreferredSize(new Dimension(100,48));h.setReorderingAllowed(false);
        h.setBorder(new MatteBorder(0,0,1,0,LINE));
        DefaultTableCellRenderer r=new DefaultTableCellRenderer(){public Component getTableCellRendererComponent(JTable table,Object value,boolean selected,boolean focus,int row,int col){Component c=super.getTableCellRendererComponent(table,value,selected,focus,row,col);c.setForeground(TEXT);c.setBackground(selected?new Color(219,234,254):(row%2==0?Color.WHITE:new Color(248,250,252)));if(c instanceof JLabel)((JLabel)c).setBorder(new EmptyBorder(0,9,0,9));return c;}};
        t.setDefaultRenderer(Object.class,r);installRowMenu(t,modelKind(m));return t;
    }
    private String modelKind(DefaultTableModel m){if(m==subjectModel)return "subject";if(m==assignmentModel)return "assignment";return "exam";}
    private void hideColumn(JTable t,int index){TableColumn c=t.getColumnModel().getColumn(index);t.removeColumn(c);}
    private void styleActionColumn(JTable t){
        int last=t.getColumnCount()-1;
        TableColumn c=t.getColumnModel().getColumn(last);
        c.setPreferredWidth(48);c.setMinWidth(48);c.setMaxWidth(48);
        c.setCellRenderer(new DefaultTableCellRenderer(){
            public Component getTableCellRendererComponent(JTable table,Object value,boolean selected,boolean focus,int row,int col){
                JLabel l=(JLabel)super.getTableCellRendererComponent(table,value,selected,focus,row,col);
                l.setHorizontalAlignment(SwingConstants.CENTER);
                l.setText("");
                l.setIcon(new MoreDotsIcon(BLUE));
                l.setBackground(selected?new Color(219,234,254):Color.WHITE);return l;
            }
        });
    }
    private void statusRenderer(JTable t,int column){t.getColumnModel().getColumn(column).setCellRenderer(new DefaultTableCellRenderer(){
        public Component getTableCellRendererComponent(JTable table,Object value,boolean selected,boolean focus,int row,int col){
            JLabel l=(JLabel)super.getTableCellRendererComponent(table,value,selected,focus,row,col);
            l.setHorizontalAlignment(SwingConstants.CENTER);
            String v=String.valueOf(value);
            Color fg="위험".equals(v)||"마감 지남".equals(v)?RED:"주의".equals(v)?new Color(180,120,0):"완료".equals(v)?GREEN:new Color(59,130,246);
            Color bg="위험".equals(v)||"마감 지남".equals(v)?new Color(254,242,242):"주의".equals(v)?new Color(255,251,235):"완료".equals(v)?new Color(236,253,245):new Color(239,246,255);
            l.setForeground(fg); l.setBackground(selected?new Color(219,234,254):bg);
            l.setFont(new Font(FONT_FAMILY,Font.BOLD,12));
            l.setBorder(new EmptyBorder(0,8,0,8)); return l;
        }});}
    private JTextField searchField(String hint){
        JTextField f=input("");
        f.setToolTipText(hint);
        f.setPreferredSize(new Dimension(285,42));
        f.setBorder(new CompoundBorder(new LineBorder(new Color(203,213,225),1,true),new EmptyBorder(9,13,9,13)));
        f.addFocusListener(new FocusAdapter(){
            public void focusGained(FocusEvent e){f.setBorder(new CompoundBorder(new LineBorder(BLUE,1,true),new EmptyBorder(9,13,9,13)));}
            public void focusLost(FocusEvent e){f.setBorder(new CompoundBorder(new LineBorder(new Color(203,213,225),1,true),new EmptyBorder(9,13,9,13)));}
        });
        return f;
    }
    private void styleCombo(JComboBox<?> combo) {
        combo.setFont(REG); combo.setForeground(TEXT); combo.setBackground(Color.WHITE);
        combo.setPreferredSize(new Dimension(150,42));
        combo.setBorder(new LineBorder(new Color(221,228,239),1,true));
        combo.setFocusable(false);
    }

    private javax.swing.event.DocumentListener simpleChange(Runnable r){return new javax.swing.event.DocumentListener(){public void insertUpdate(javax.swing.event.DocumentEvent e){r.run();}public void removeUpdate(javax.swing.event.DocumentEvent e){r.run();}public void changedUpdate(javax.swing.event.DocumentEvent e){r.run();}};}
    private JLabel emptyLabel(String text){JLabel l=new JLabel(text,SwingConstants.CENTER);l.setForeground(MUTED);return l;}
    private JLabel chip(String text,Color c){JLabel l=new JLabel(text);l.setForeground(c);l.setBorder(new EmptyBorder(5,8,5,8));return l;}
    private JButton primary(String text){JButton b=new RoundedButton(text,BLUE,Color.WHITE);styleButton(b,BLUE,Color.WHITE);return b;}
    private JButton secondary(String text){JButton b=new RoundedButton(text,Color.WHITE,TEXT);styleButton(b,Color.WHITE,TEXT);b.setBorder(new EmptyBorder(9,14,9,14));return b;}
    private void styleButton(JButton b,Color bg,Color fg){
        b.setUI(new javax.swing.plaf.basic.BasicButtonUI());b.setOpaque(true);b.setContentAreaFilled(true);
        b.setBorderPainted(true);b.setBackground(bg);b.setForeground(fg);b.setFocusPainted(false);
        b.setFont(MED);b.setBorder(new CompoundBorder(new LineBorder(bg.equals(BLUE)?BLUE:LINE,1,true),new EmptyBorder(10,16,10,16)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Color hover=bg.equals(BLUE)?new Color(37,99,235):new Color(241,245,249);
        b.addMouseListener(new MouseAdapter(){
            public void mouseEntered(MouseEvent e){b.setBackground(hover);}
            public void mouseExited(MouseEvent e){b.setBackground(bg);}
            public void mousePressed(MouseEvent e){b.setBackground(bg.equals(BLUE)?new Color(29,78,216):new Color(226,232,240));}
            public void mouseReleased(MouseEvent e){b.setBackground(hover);}
        });
    }
    // Additional premium features: priority engine, Pomodoro and interoperable exports.
    private JPanel plannerPage(){
        JPanel root=new JPanel(new BorderLayout(0,18));root.setOpaque(false);
        root.add(pageHeader("스마트 플래너","마감일, 미완료 작업 및 긴급도를 기반으로 우선순위를 추천합니다."),BorderLayout.NORTH);
        JPanel main=new JPanel(new BorderLayout(0,16));main.setOpaque(false);
        service.ProductivityService planner=new service.ProductivityService();
        java.util.List<service.ProductivityService.Recommendation> list=planner.priorities(data,LocalDate.now());
        DefaultTableModel m=readOnlyModel("우선순위","과제","과목","마감일","진행률","추천 이유");
        for(service.ProductivityService.Recommendation r:list){Subject subject=findSubject(r.assignment.getSubjectId());m.addRow(new Object[]{r.score,r.assignment.getTitle(),subject==null?"-":subject.getName(),r.assignment.getDueDate(),r.assignment.getProgressPercent()+"%",r.reason});}
        JTable table=styledTable(m);table.setRowHeight(43);
        main.add(panel("우선순위 추천 · "+list.size()+"개",new JScrollPane(table)),BorderLayout.CENTER);
        String summary=String.format(java.util.Locale.US,"과제 완료율 %.0f%%   |   앞으로 7일 일정 %d개",planner.completionRate(data),planner.workload(data,LocalDate.now(),7).values().stream().mapToInt(Integer::intValue).sum());
        JLabel hint=new JLabel(summary);hint.setFont(MED);hint.setForeground(NAVY);hint.setBorder(new EmptyBorder(10,12,10,12));main.add(hint,BorderLayout.SOUTH);
        root.add(main,BorderLayout.CENTER);return root;
    }
    private javax.swing.Timer focusTimer;
    private int focusSeconds=25*60;
    private boolean focusRunning=false;
    private JPanel focusPage(){
        JPanel root=new JPanel(new BorderLayout());root.setOpaque(false);
        root.add(pageHeader("집중 타이머","25분 집중 · 5분 휴식, 오프라인 Pomodoro"),BorderLayout.NORTH);
        JPanel center=new JPanel(new GridBagLayout());center.setOpaque(false);
        JPanel box=new JPanel();box.setLayout(new BoxLayout(box,BoxLayout.Y_AXIS));box.setOpaque(false);
        JLabel clock=new JLabel(String.format("%02d:%02d",focusSeconds/60,focusSeconds%60),SwingConstants.CENTER);
        clock.setFont(new Font(FONT_FAMILY,Font.BOLD,78));clock.setForeground(NAVY);clock.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel status=new JLabel("집중 세션",SwingConstants.CENTER);status.setFont(MED);status.setAlignmentX(Component.CENTER_ALIGNMENT);
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.CENTER,14,20));controls.setOpaque(false);
        JButton toggle=new JButton(focusRunning?"일시정지":"시작");JButton reset=new JButton("25분 초기화");JButton breakButton=new JButton("5분 휴식");
        controls.add(toggle);controls.add(reset);controls.add(breakButton);
        if(focusTimer!=null)focusTimer.stop();
        focusTimer=new javax.swing.Timer(1000,e->{if(focusSeconds>0)focusSeconds--;clock.setText(String.format("%02d:%02d",focusSeconds/60,focusSeconds%60));if(focusSeconds==0){focusTimer.stop();focusRunning=false;toggle.setText("시작");Toolkit.getDefaultToolkit().beep();JOptionPane.showMessageDialog(this,"세션이 끝났습니다!");}});
        if(focusRunning)focusTimer.start();
        toggle.addActionListener(e->{focusRunning=!focusRunning;if(focusRunning)focusTimer.start();else focusTimer.stop();toggle.setText(focusRunning?"일시정지":"시작");});
        reset.addActionListener(e->{focusTimer.stop();focusRunning=false;focusSeconds=1500;clock.setText("25:00");status.setText("집중 세션");toggle.setText("시작");});
        breakButton.addActionListener(e->{focusTimer.stop();focusRunning=false;focusSeconds=300;clock.setText("05:00");status.setText("휴식 세션");toggle.setText("시작");});
        box.add(clock);box.add(Box.createVerticalStrut(12));box.add(status);box.add(controls);center.add(box);root.add(center,BorderLayout.CENTER);return root;
    }
    private JPanel exportPage(){
        JPanel root=new JPanel(new BorderLayout());root.setOpaque(false);
        root.add(pageHeader("데이터 내보내기","다른 일정 앱과 스프레드시트에서 사용할 수 있는 표준 형식"),BorderLayout.NORTH);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,20,20));actions.setOpaque(false);
        JButton csv=new JButton("CSV 내보내기");JButton ics=new JButton("캘린더 (.ics) 내보내기");
        csv.addActionListener(e->exportFile(false));ics.addActionListener(e->exportFile(true));
        actions.add(csv);actions.add(ics);
        JTextArea info=new JTextArea("CSV: 과제, 시험, 과목, 날짜 및 진행률을 Excel에서 확인할 수 있습니다.\n\nICS: Google Calendar, Outlook 등에서 일정을 가져올 수 있습니다.\n\n파일은 사용자가 지정한 위치에만 저장되며 네트워크로 전송되지 않습니다.");
        info.setFont(REG);info.setEditable(false);info.setOpaque(false);info.setBorder(new EmptyBorder(20,20,20,20));
        JPanel body=new JPanel(new BorderLayout());body.setOpaque(false);body.add(actions,BorderLayout.NORTH);body.add(info,BorderLayout.CENTER);
        root.add(panel("내 데이터",body),BorderLayout.CENTER);return root;
    }
    private void exportFile(boolean calendar){
        JFileChooser chooser=new JFileChooser();chooser.setSelectedFile(new java.io.File(calendar?"smartacademic-calendar.ics":"smartacademic-export.csv"));
        if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        java.nio.file.Path path=chooser.getSelectedFile().toPath();
        if(java.nio.file.Files.exists(path)&&JOptionPane.showConfirmDialog(this,"기존 파일을 덮어쓸까요?","확인",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        try{service.ExportService exporter=new service.ExportService();if(calendar)exporter.exportCalendar(data,path);else exporter.exportCsv(data,path);JOptionPane.showMessageDialog(this,"내보내기 완료: "+path);}
        catch(java.io.IOException ex){JOptionPane.showMessageDialog(this,"내보내기 실패: "+ex.getMessage(),"오류",JOptionPane.ERROR_MESSAGE);}
    }

    private void saveData(){if(dataLoadFailed){message("데이터 복구 전에는 저장할 수 없어.");return;}try{database.save(account, data);}catch(Exception ex){message("저장 실패: "+ex.getMessage());}}
    private void loadData(){try{data=database.load(account);}catch(Exception ex){data=new AppData();dataLoadFailed=true;SwingUtilities.invokeLater(()->JOptionPane.showMessageDialog(this,"데이터를 불러오지 못했어. 기존 파일을 확인해줘.\n"+ex.getMessage(),"데이터 오류",JOptionPane.ERROR_MESSAGE));}}
    private void message(String text){JOptionPane.showMessageDialog(this,text,"안내",JOptionPane.INFORMATION_MESSAGE);}

    private static class ProfileCard extends JPanel {
        ProfileCard(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(26,49,78));
            g2.fillRoundRect(0,0,getWidth(),getHeight(),18,18);
            g2.setColor(new Color(255,255,255,18));
            g2.drawRoundRect(0,0,getWidth()-1,getHeight()-1,18,18);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class CircleAvatar extends JLabel {
        CircleAvatar(String text) {
            super(text,SwingConstants.CENTER);
            setForeground(Color.WHITE);
            setFont(new Font(FONT_FAMILY,Font.BOLD,30));
            setOpaque(false);
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(59,130,246));
            g2.fillOval(0,0,getWidth(),getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Font-independent vector icons. All symbols are drawn with Java2D,
     * avoiding missing-glyph boxes on Windows/Eclipse installations.
     */
    private static class VectorIcon implements Icon {
        private final String type;
        private final int size;
        VectorIcon(String type,int size){this.type=type;this.size=size;}
        public int getIconWidth(){return size;}
        public int getIconHeight(){return size;}
        public void paintIcon(Component c,Graphics g,int x,int y){
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            Color color=c!=null?c.getForeground():new Color(203,213,225);
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            int ox=x+2,oy=y+2,w=size-4,h=size-4;
            switch(type){
                case "dashboard":
                    g2.drawRoundRect(ox,oy,w/2-2,h/2-2,3,3);
                    g2.drawRoundRect(ox+w/2+2,oy,w/2-2,h/2-2,3,3);
                    g2.drawRoundRect(ox,oy+h/2+2,w/2-2,h/2-2,3,3);
                    g2.drawRoundRect(ox+w/2+2,oy+h/2+2,w/2-2,h/2-2,3,3);
                    break;
                case "subjects":
                    g2.drawRoundRect(ox+2,oy,w-4,h,3,3);
                    g2.drawLine(ox+6,oy+5,ox+w-6,oy+5);
                    g2.drawLine(ox+6,oy+9,ox+w-6,oy+9);
                    g2.drawLine(ox+6,oy+13,ox+w-9,oy+13);
                    break;
                case "assignments":
                    for(int i=0;i<3;i++){
                        int yy=oy+3+i*5;
                        g2.drawRoundRect(ox,yy,3,3,1,1);
                        g2.drawLine(ox+6,yy+1,ox+w,yy+1);
                    }
                    break;
                case "exams":
                    g2.drawOval(ox+1,oy+1,w-2,h-2);
                    g2.drawLine(ox+w/2,oy+4,ox+w/2,oy+h/2);
                    g2.drawLine(ox+w/2,oy+h/2,ox+w-4,oy+h/2+2);
                    break;
                case "calendar":
                    g2.drawRoundRect(ox,oy+3,w,h-3,3,3);
                    g2.drawLine(ox,oy+7,ox+w,oy+7);
                    g2.drawLine(ox+5,oy,ox+5,oy+5);
                    g2.drawLine(ox+w-5,oy,ox+w-5,oy+5);
                    break;
                case "grades":
                    g2.drawLine(ox+2,oy+3,ox+w-2,oy+3);
                    g2.drawLine(ox+2,oy+h/2,ox+w-2,oy+h/2);
                    g2.drawLine(ox+2,oy+h-3,ox+w-2,oy+h-3);
                    g2.drawLine(ox+w/2,oy+1,ox+w/2,oy+h-1);
                    break;
                case "completed":
                    g2.drawLine(ox+2,oy+h/2,ox+w/2-1,oy+h-3);
                    g2.drawLine(ox+w/2-1,oy+h-3,ox+w-2,oy+2);
                    break;
                case "chevron-down":
                    g2.drawLine(ox+3,oy+6,ox+w/2,oy+h-5);
                    g2.drawLine(ox+w/2,oy+h-5,ox+w-3,oy+6);
                    break;
                case "search":
                    g2.drawOval(ox+1,oy+1,w-7,h-7);g2.drawLine(ox+w-6,oy+h-6,ox+w-1,oy+h-1);break;
                case "bell":
                    g2.drawArc(ox+3,oy+2,w-6,h-5,0,180);g2.drawLine(ox+3,oy+9,ox+3,oy+13);
                    g2.drawLine(ox+w-3,oy+9,ox+w-3,oy+13);g2.drawLine(ox+3,oy+13,ox+w-3,oy+13);
                    g2.fillOval(ox+w/2-1,oy+h-2,3,3);break;
                case "settings":
                    g2.drawOval(ox+4,oy+4,w-8,h-8);g2.drawOval(ox+7,oy+7,w-14,h-14);
                    for(int i=0;i<8;i++){double a=Math.PI*i/4.0;int cx=ox+w/2,cy=oy+h/2;
                        g2.drawLine(cx+(int)(Math.cos(a)*(w/2-4)),cy+(int)(Math.sin(a)*(h/2-4)),
                                    cx+(int)(Math.cos(a)*(w/2-1)),cy+(int)(Math.sin(a)*(h/2-1)));}
                    break;
                case "warning":
                    Polygon p=new Polygon(new int[]{ox+w/2,ox+w-1,ox+1},new int[]{oy+1,oy+h-1,oy+h-1},3);
                    g2.drawPolygon(p);
                    g2.drawLine(ox+w/2,oy+6,ox+w/2,oy+11);
                    g2.fillOval(ox+w/2-1,oy+14,2,2);
                    break;
            }
            g2.dispose();
        }
    }

    private static class DotIcon implements Icon {
        private final Color color;
        DotIcon(Color color){this.color=color;}
        public int getIconWidth(){return 10;}
        public int getIconHeight(){return 10;}
        public void paintIcon(Component c,Graphics g,int x,int y){
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);g2.fillOval(x+1,y+1,8,8);g2.dispose();
        }
    }

    private static class MoreDotsIcon implements Icon {
        private final Color color;
        MoreDotsIcon(Color color){this.color=color;}
        public int getIconWidth(){return 18;}
        public int getIconHeight(){return 18;}
        public void paintIcon(Component c,Graphics g,int x,int y){
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            for(int i=0;i<3;i++)g2.fillOval(x+7,y+2+i*6,4,4);
            g2.dispose();
        }
    }

    private static class WeekMiniChart extends JComponent {
        private final int[] tasks=new int[7], exams=new int[7];
        WeekMiniChart(List<Assignment> assignments,List<Exam> examItems) {
            LocalDate today=LocalDate.now();
            for(Assignment a:assignments){long d=java.time.temporal.ChronoUnit.DAYS.between(today,a.getDueDate());if(d>=0&&d<7)tasks[(int)d]++;}
            for(Exam e:examItems){long d=java.time.temporal.ChronoUnit.DAYS.between(today,e.getExamDate());if(d>=0&&d<7)exams[(int)d]++;}
            setPreferredSize(new Dimension(280,82));setMinimumSize(new Dimension(180,72));setOpaque(false);
        }
        protected void paintComponent(Graphics g){
            super.paintComponent(g); Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int max=1;for(int i=0;i<7;i++)max=Math.max(max,tasks[i]+exams[i]);
            int gap=10, bw=Math.max(10,(getWidth()-24-gap*6)/7), base=getHeight()-18, ch=getHeight()-30;
            String[] labels={"오늘","+1","+2","+3","+4","+5","+6"};
            for(int i=0;i<7;i++){
                int total=tasks[i]+exams[i], h=total==0?3:Math.max(5,(int)(ch*(double)total/max));
                int x=12+i*(bw+gap), th=total==0?3:(int)(h*tasks[i]/(double)total), eh=h-th;
                g2.setColor(new Color(232,238,248));g2.fillRoundRect(x,base-h,bw,h,7,7);
                if(th>0){g2.setColor(new Color(59,130,246));g2.fillRoundRect(x,base-th,bw,th,7,7);}
                if(eh>0){g2.setColor(new Color(167,139,250));g2.fillRoundRect(x,base-h,bw,eh,7,7);}
                g2.setColor(new Color(148,163,184));g2.setFont(new Font(FONT_FAMILY,Font.PLAIN,9));
                FontMetrics fm=g2.getFontMetrics();g2.drawString(labels[i],x+(bw-fm.stringWidth(labels[i]))/2,getHeight()-3);
            }
            g2.dispose();
        }
    }

    private static class DarkCard extends JPanel {
        DarkCard(LayoutManager layout){super(layout);setOpaque(false);}
        protected void paintComponent(Graphics g){
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setPaint(new GradientPaint(0,0,new Color(20,38,67),getWidth(),getHeight(),new Color(36,61,98)));
            g2.fillRoundRect(0,0,getWidth()-4,getHeight()-8,18,18);
            g2.setColor(new Color(255,255,255,24));g2.drawRoundRect(0,0,getWidth()-5,getHeight()-9,18,18);
            g2.dispose();super.paintComponent(g);
        }
    }

    private static class RoundedButton extends JButton {
        private final Color fill;
        RoundedButton(String text,Color fill,Color foreground){super(text);this.fill=fill;setForeground(foreground);setOpaque(false);setContentAreaFilled(false);setFocusPainted(false);}
        protected void paintComponent(Graphics g){
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            Color c=getModel().isPressed()?fill.darker():getModel().isRollover()?(fill.equals(BLUE)?new Color(37,99,235):new Color(241,245,249)):fill;
            g2.setColor(c);g2.fillRoundRect(0,0,getWidth()-1,getHeight()-1,11,11);
            g2.dispose();super.paintComponent(g);
        }
    }

    private static class PremiumCard extends JPanel {
        PremiumCard(LayoutManager layout){super(layout);setOpaque(false);}
        @Override protected void paintComponent(Graphics g){
            Graphics2D g2=(Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int arc=18;
            g2.setColor(new Color(15,23,42,13));
            g2.fillRoundRect(2,5,getWidth()-4,getHeight()-6,arc,arc);
            g2.setColor(Color.WHITE);
            g2.fillRoundRect(0,0,getWidth()-4,getHeight()-8,arc,arc);
            g2.setColor(new Color(226,232,240));
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(0,0,getWidth()-5,getHeight()-9,arc,arc);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class AgendaItem {
        LocalDate date;String title,type;Color color;
        AgendaItem(LocalDate d,String t,String ty,Color c){date=d;title=t;type=ty;color=c;}
    }
}
