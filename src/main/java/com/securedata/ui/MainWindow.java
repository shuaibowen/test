package com.securedata.ui;

import com.securedata.core.DatabaseManager;
import com.securedata.core.PlatformDetector;
import com.securedata.security.SQLExecutor;
import com.securedata.security.UserIdentityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.DefaultCaret;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.Map;
import java.util.Vector;

public class MainWindow extends JFrame {
    private static final Logger logger = LoggerFactory.getLogger(MainWindow.class);
    
    private final DatabaseManager dbManager;
    private final SQLExecutor sqlExecutor;
    private final UserIdentityManager identityManager;
    
    private JPanel contentPane;
    private JTextArea sqlTextArea;
    private JTable resultTable;
    private DefaultTableModel tableModel;
    private JLabel statusLabel;
    private JLabel userLabel;
    private JTextArea messageArea;
    private JList<String> tableList;
    private DefaultListModel<String> tableListModel;
    private JSplitPane splitPane;
    
    public MainWindow(DatabaseManager dbManager, UserIdentityManager identityManager) {
        this.dbManager = dbManager;
        this.identityManager = identityManager;
        this.sqlExecutor = new SQLExecutor(dbManager);
        
        initComponents();
        loadTableList();
        updateStatus("就绪");
    }
    
    private void initComponents() {
        setTitle("安全数据桌面应用 v1.0 - DuckDB加密数据库");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setBounds(100, 100, 1200, 800);
        setMinimumSize(new Dimension(900, 600));
        
        contentPane = new JPanel(new BorderLayout(10, 10));
        contentPane.setBorder(new EmptyBorder(10, 10, 10, 10));
        setContentPane(contentPane);
        
        JPanel topPanel = createTopPanel();
        contentPane.add(topPanel, BorderLayout.NORTH);
        
        splitPane = createMainPanel();
        contentPane.add(splitPane, BorderLayout.CENTER);
        
        JPanel bottomPanel = createBottomPanel();
        contentPane.add(bottomPanel, BorderLayout.SOUTH);
    }
    
    private JPanel createTopPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 0));
        panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        
        JPanel infoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 5));
        
        userLabel = new JLabel("用户: " + identityManager.getUserId());
        userLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        infoPanel.add(userLabel);
        
        PlatformDetector.PlatformInfo platform = new PlatformDetector().detect();
        JLabel platformLabel = new JLabel("平台: " + platform.getType().getDescription());
        platformLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        infoPanel.add(platformLabel);
        
        panel.add(infoPanel, BorderLayout.WEST);
        
        JButton helpBtn = new JButton("使用帮助");
        helpBtn.addActionListener(e -> showHelp());
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        rightPanel.add(helpBtn);
        panel.add(rightPanel, BorderLayout.EAST);
        
        return panel;
    }
    
    private JSplitPane createMainPanel() {
        JPanel leftPanel = createTableListPanel();
        
        JPanel rightPanel = new JPanel(new BorderLayout(5, 5));
        
        JPanel sqlPanel = createSQLPanel();
        rightPanel.add(sqlPanel, BorderLayout.NORTH);
        
        JPanel resultPanel = createResultPanel();
        rightPanel.add(resultPanel, BorderLayout.CENTER);
        
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPanel, rightPanel);
        splitPane.setDividerLocation(200);
        splitPane.setOneTouchExpandable(true);
        
        return splitPane;
    }
    
    private JPanel createTableListPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(new TitledBorder("数据库表"));
        
        tableListModel = new DefaultListModel<>();
        tableList = new JList<>(tableListModel);
        tableList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    String tableName = tableList.getSelectedValue();
                    if (tableName != null) {
                        sqlTextArea.setText("SELECT * FROM " + tableName + " LIMIT 100;");
                    }
                }
            }
        });
        
        JScrollPane scrollPane = new JScrollPane(tableList);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 5));
        JButton refreshBtn = new JButton("刷新");
        refreshBtn.addActionListener(e -> loadTableList());
        JButton schemaBtn = new JButton("表结构");
        schemaBtn.addActionListener(e -> showTableSchema());
        buttonPanel.add(refreshBtn);
        buttonPanel.add(schemaBtn);
        panel.add(buttonPanel, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private JPanel createSQLPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(new TitledBorder("SQL查询"));
        
        sqlTextArea = new JTextArea(6, 0);
        sqlTextArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        sqlTextArea.setLineWrap(true);
        sqlTextArea.setWrapStyleWord(true);
        sqlTextArea.setText("-- 输入SQL语句后点击执行按钮\nSELECT * FROM your_table LIMIT 100;");
        
        JScrollPane scrollPane = new JScrollPane(sqlTextArea);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        
        JButton executeBtn = new JButton("执行 (F5)");
        executeBtn.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        executeBtn.addActionListener(e -> executeSQL());
        buttonPanel.add(executeBtn);
        
        JButton clearBtn = new JButton("清空");
        clearBtn.addActionListener(e -> {
            sqlTextArea.setText("");
            clearResults();
        });
        buttonPanel.add(clearBtn);
        
        JButton templateBtn = new JButton("示例查询");
        templateBtn.addActionListener(e -> showTemplates());
        buttonPanel.add(templateBtn);
        
        panel.add(buttonPanel, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private JPanel createResultPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(new TitledBorder("查询结果"));
        
        Vector<String> columns = new Vector<>();
        columns.add("结果");
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        
        resultTable = new JTable(tableModel);
        resultTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        resultTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        resultTable.setRowHeight(25);
        resultTable.getTableHeader().setReorderingAllowed(true);
        
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                if (c instanceof JLabel) {
                    ((JLabel) c).setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));
                }
                return c;
            }
        };
        
        resultTable.setDefaultRenderer(Object.class, renderer);
        
        JScrollPane scrollPane = new JScrollPane(resultTable);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 0));
        
        statusLabel = new JLabel("就绪");
        statusLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        panel.add(statusLabel, BorderLayout.WEST);
        
        messageArea = new JTextArea(3, 0);
        messageArea.setEditable(false);
        messageArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        messageArea.setBackground(new Color(245, 245, 245));
        
        DefaultCaret caret = (DefaultCaret) messageArea.getCaret();
        caret.setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);
        
        JScrollPane scrollPane = new JScrollPane(messageArea);
        scrollPane.setBorder(new TitledBorder("消息日志"));
        panel.add(scrollPane, BorderLayout.CENTER);
        
        return panel;
    }
    
    private void loadTableList() {
        try {
            List<String> tables = sqlExecutor.getAvailableTables();
            tableListModel.clear();
            
            if (tables != null) {
                for (String table : tables) {
                    tableListModel.addElement(table);
                }
            }
            
            logMessage("已加载 " + (tables != null ? tables.size() : 0) + " 个表");
        } catch (Exception e) {
            logMessage("加载表列表失败: " + e.getMessage());
            logger.error("加载表列表失败", e);
        }
    }
    
    private void executeSQL() {
        String sql = sqlTextArea.getText().trim();
        
        if (sql.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入SQL语句", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        updateStatus("正在执行...");
        
        new SwingWorker<SQLExecutor.ExecutionResult, Void>() {
            @Override
            protected SQLExecutor.ExecutionResult doInBackground() {
                return sqlExecutor.execute(sql);
            }
            
            @Override
            protected void done() {
                try {
                    SQLExecutor.ExecutionResult result = get();
                    displayResult(result);
                } catch (Exception e) {
                    logMessage("执行失败: " + e.getMessage());
                    logger.error("执行失败", e);
                }
            }
        }.execute();
    }
    
    private void displayResult(SQLExecutor.ExecutionResult result) {
        clearResults();
        
        if (!result.isSuccess()) {
            logMessage("错误: " + result.getErrorMessage());
            JOptionPane.showMessageDialog(this, result.getErrorMessage(), 
                "执行错误", JOptionPane.ERROR_MESSAGE);
            updateStatus("执行失败");
            return;
        }
        
        if (result.getWarning() != null) {
            logMessage("警告: " + result.getWarning());
        }
        
        if (result.isHasResultSet()) {
            displayTableResult(result);
        } else {
            logMessage(result.getMessage() + " (耗时: " + result.getExecutionTime() + "ms)");
        }
        
        if (result.getRows() != null) {
            logMessage("返回 " + result.getRows().size() + " 行数据");
        }
        
        updateStatus("执行完成");
    }
    
    private void displayTableResult(SQLExecutor.ExecutionResult result) {
        Vector<String> columns = new Vector<>(result.getColumns());
        Vector<Vector<Object>> data = new Vector<>();
        
        for (Map<String, Object> row : result.getRows()) {
            Vector<Object> rowData = new Vector<>();
            for (String col : result.getColumns()) {
                Object value = row.get(col);
                rowData.add(value != null ? value.toString() : "NULL");
            }
            data.add(rowData);
        }
        
        tableModel.setDataVector(data, columns);
        
        int rowCount = resultTable.getRowCount();
        int colCount = resultTable.getColumnCount();
        
        for (int i = 0; i < colCount; i++) {
            int width = resultTable.getColumnName(i).length() * 10;
            resultTable.getColumnModel().getColumn(i).setPreferredWidth(Math.max(width, 100));
        }
        
        resultTable.repaint();
    }
    
    private void clearResults() {
        tableModel.setRowCount(0);
        tableModel.setColumnCount(0);
        Vector<String> cols = new Vector<>();
        cols.add("结果");
        tableModel.setColumnIdentifiers(cols);
    }
    
    private void showTableSchema() {
        String selectedTable = tableList.getSelectedValue();
        
        if (selectedTable == null) {
            JOptionPane.showMessageDialog(this, "请先选择一个表", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        List<Map<String, String>> schema = sqlExecutor.getTableSchema(selectedTable);
        
        if (schema == null || schema.isEmpty()) {
            logMessage("无法获取表结构: " + selectedTable);
            return;
        }
        
        StringBuilder sb = new StringBuilder();
        sb.append("表: ").append(selectedTable).append("\n\n");
        sb.append(String.format("%-20s %-20s %-10s %s\n", "列名", "类型", "大小", "可空"));
        sb.append("----------------------------------------------------------------\n");
        
        for (Map<String, String> col : schema) {
            sb.append(String.format("%-20s %-20s %-10s %s\n",
                col.get("name"),
                col.get("type"),
                col.get("size"),
                col.get("nullable")));
        }
        
        JTextArea textArea = new JTextArea(sb.toString());
        textArea.setEditable(false);
        textArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        
        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setPreferredSize(new Dimension(600, 400));
        
        JOptionPane.showMessageDialog(this, scrollPane, "表结构 - " + selectedTable, 
            JOptionPane.INFORMATION_MESSAGE);
    }
    
    private void showTemplates() {
        String[] templates = {
            "SELECT * FROM table_name LIMIT 100;",
            "SELECT column1, column2 FROM table_name WHERE condition;",
            "INSERT INTO table_name (col1, col2) VALUES (val1, val2);",
            "UPDATE table_name SET column = value WHERE condition;",
            "DELETE FROM table_name WHERE condition;"
        };
        
        JList<String> list = new JList<>(templates);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        
        JScrollPane scrollPane = new JScrollPane(list);
        scrollPane.setPreferredSize(new Dimension(400, 200));
        
        int choice = JOptionPane.showOptionDialog(this, scrollPane, "选择示例查询",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE,
            null, null, null);
        
        if (choice == JOptionPane.OK_OPTION && list.getSelectedValue() != null) {
            sqlTextArea.setText(list.getSelectedValue());
        }
    }
    
    private void showHelp() {
        String helpText = """
            安全数据桌面应用 - 使用帮助
            
            功能说明:
            1. 数据安全: 所有数据使用AES/SM4加密存储
            2. 自动解密: 打开应用时自动解密，离开时自动加密
            3. 身份绑定: 每个用户有唯一的身份标识
            
            SQL操作:
            - 支持 SELECT 查询
            - 支持 INSERT/UPDATE/DELETE 操作
            - 危险操作 (DROP/TRUNCATE) 被禁止
            
            使用流程:
            1. 双击左侧表名可快速查看数据
            2. 在SQL编辑区输入查询语句
            3. 点击"执行"按钮运行查询
            4. 结果显示在下方表格中
            
            快捷键:
            - F5: 执行SQL
            """;
        
        JTextArea textArea = new JTextArea(helpText);
        textArea.setEditable(false);
        textArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        
        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setPreferredSize(new Dimension(500, 400));
        
        JOptionPane.showMessageDialog(this, scrollPane, "使用帮助", 
            JOptionPane.INFORMATION_MESSAGE);
    }
    
    private void updateStatus(String status) {
        statusLabel.setText(status + " | " + identityManager.getUserId());
    }
    
    private void logMessage(String message) {
        messageArea.append("[" + java.time.LocalTime.now().toString().substring(0, 8) + "] " + message + "\n");
        messageArea.setCaretPosition(messageArea.getDocument().getLength());
    }
}
