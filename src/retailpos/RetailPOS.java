package retailpos;

import java.awt.*;
import java.awt.event.*;
import java.text.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import javax.swing.table.*;

/**
 * Retail Shop — Full POS + Back Office System
 * ─────────────────────────────────────────────
 * HOW TO RUN IN ECLIPSE:
 *   1. File → New → Java Project (name: RetailShop)
 *   2. UNCHECK "Create module-info.java"
 *   3. Right-click src → New → Package → name: retailpos
 *   4. Right-click retailpos → New → Class → name: RetailPOS
 *   5. Delete generated code, paste this entire file
 *   6. Right-click RetailPOS.java → Run As → Java Application
 *
 * If Eclipse shows wildcard import errors:
 *   Project → Properties → Java Compiler → set compliance to 1.8
 */
public class RetailPOS extends JFrame {

    // ══════════════════════════════════════════════════════════
    //  THEME
    // ══════════════════════════════════════════════════════════
    static final Color BG       = new Color(245,248,252);
    static final Color NAVY     = new Color(15, 52, 96);
    static final Color BLUE     = new Color(25, 118,210);
    static final Color GREEN    = new Color(27,153, 86);
    static final Color RED      = new Color(211, 47, 47);
    static final Color ORANGE   = new Color(230,120,  0);
    static final Color GOLD     = new Color(183,140,  0);
    static final Color WHITE    = Color.WHITE;
    static final Color PANEL    = new Color(255,255,255);
    static final Color STRIPE   = new Color(235,242,255);
    static final Color BORDER   = new Color(200,212,228);
    static final Color MUTED    = new Color(120,140,165);

    static final Font FT  = new Font("Arial",Font.BOLD, 19);
    static final Font FH  = new Font("Arial",Font.BOLD, 13);
    static final Font FB  = new Font("Arial",Font.PLAIN,13);
    static final Font FS  = new Font("Arial",Font.PLAIN,11);
    static final Font FC  = new Font("Courier New",Font.PLAIN,12);
    static final Font FBG = new Font("Arial",Font.BOLD, 15);

    // ══════════════════════════════════════════════════════════
    //  DATA MODELS
    // ══════════════════════════════════════════════════════════
    static class Category {
        String id, name;
        Category(String id,String name){this.id=id;this.name=name;}
        public String toString(){return name;}
    }

    static class Product {
        String sku;        // 6-digit shop code assigned by owner
        String barcode;    // manufacturer barcode (EAN/UPC)
        String name;
        String categoryId;
        double costPrice;
        double sellPrice;
        int    stock;      // current stock
        int    received;   // total units ever received
        int    sold;       // total units sold
        int    damaged;    // units written off as damaged
        int    taken;      // units taken/used internally
        Date   expiry;     // nullable
        String supplier;
        int    reorderLevel;

        Product(String sku,String barcode,String name,String catId,
                double cost,double sell,int stock,String supplier,int reorder){
            this.sku=sku; this.barcode=barcode; this.name=name; this.categoryId=catId;
            this.costPrice=cost; this.sellPrice=sell; this.stock=stock;
            this.received=stock; this.supplier=supplier; this.reorderLevel=reorder;
        }
        String stockStatus(){
            if(stock<=0)          return "Out of Stock";
            if(stock<=reorderLevel) return "Low Stock";
            return "In Stock";
        }
    }

    static class Customer {
        String id, name, phone;
        int    points;
        double totalSpent;
        Customer(String id,String name,String phone){
            this.id=id;this.name=name;this.phone=phone;
        }
    }

    static class CartItem {
        Product p; int qty;
        CartItem(Product p,int q){this.p=p;this.qty=q;}
        double subtotal(){return p.sellPrice*qty;}
    }

    static class SaleRecord {
        String   receiptNo, customerId, cashier;
        Date     date;
        List<CartItem> items;
        double   total,cash,change,pointsEarned,pointsRedeemed;
        SaleRecord(String r,String cid,String cashier,Date d,List<CartItem> items,
                   double total,double cash,double change,double earned,double redeemed){
            this.receiptNo=r;this.customerId=cid;this.cashier=cashier;this.date=d;
            this.items=items;this.total=total;this.cash=cash;this.change=change;
            this.pointsEarned=earned;this.pointsRedeemed=redeemed;
        }
    }

    static class StockMovement {
        String   productSku, type, note, cashier;
        int      qty;
        Date     date;
        StockMovement(String sku,String type,int qty,String note,String cashier){
            this.productSku=sku;this.type=type;this.qty=qty;
            this.note=note;this.cashier=cashier;this.date=new Date();
        }
    }

    static class PurchaseOrder {
        String   id,supplier,status,cashier;
        Date     orderDate, expectedDate;
        List<String[]> lines; // [sku,name,qty,costPrice]
        double   total;
        PurchaseOrder(String id,String supplier,String cashier){
            this.id=id;this.supplier=supplier;this.cashier=cashier;
            this.status="Pending";this.orderDate=new Date();
            this.lines=new ArrayList<>();
        }
    }

    // ══════════════════════════════════════════════════════════
    //  APPLICATION STATE
    // ══════════════════════════════════════════════════════════
    List<Category>      categories  = new ArrayList<>();
    List<Product>       products    = new ArrayList<>();
    List<Customer>      customers   = new ArrayList<>();
    List<CartItem>      cart        = new ArrayList<>();
    List<SaleRecord>    sales       = new ArrayList<>();
    List<StockMovement> movements   = new ArrayList<>();
    List<PurchaseOrder> orders      = new ArrayList<>();

    int receiptSeq = 1000;
    int poSeq      = 100;
    int custSeq    = 1;

    // Points: 1 point per KES 100 spent; 1 point = KES 1 on redemption
    static final double POINTS_PER_100 = 1.0;
    static final double POINT_VALUE    = 1.0;

    DecimalFormat money = new DecimalFormat("#,##0.00");
    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm");
    SimpleDateFormat dOnly= new SimpleDateFormat("dd/MM/yyyy");

    String currentCashier = "Cashier 1";

    // POS UI references
    DefaultListModel<String> productListModel = new DefaultListModel<>();
    JList<String>   productList;
    JTextField      txtSearch;
    DefaultTableModel cartTM;
    JLabel          lblTotal, lblStatus, lblPoints;
    JTextField      txtCustomerSearch;
    JLabel          lblCustomerInfo;
    Customer        selectedCustomer = null;

    // Back-office table models
    DefaultTableModel invTM, movTM, saleTM, orderTM, custTM;

    // ══════════════════════════════════════════════════════════
    //  ENTRY POINT
    // ══════════════════════════════════════════════════════════
    public static void main(String[] args){
        SwingUtilities.invokeLater(new Runnable(){
            public void run(){ new RetailPOS(); }
        });
    }

    public RetailPOS(){
        super("Retail Shop  —  POS & Back Office");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1360,780);
        setMinimumSize(new Dimension(1100,650));
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG);
        seedData();
        buildUI();
        setVisible(true);
    }

    // ══════════════════════════════════════════════════════════
    //  UI SKELETON
    // ══════════════════════════════════════════════════════════
    void buildUI(){
        setLayout(new BorderLayout());
        add(makeHeader(),    BorderLayout.NORTH);
        add(makeTabs(),      BorderLayout.CENTER);
        add(makeStatusBar(), BorderLayout.SOUTH);
    }

    JPanel makeHeader(){
        JPanel p=new JPanel(new BorderLayout());
        p.setBackground(NAVY);
        p.setPreferredSize(new Dimension(0,58));
        p.setBorder(new EmptyBorder(0,16,0,16));
        JLabel t=new JLabel("  Retail Shop  —  Point of Sale & Back Office");
        t.setFont(FT); t.setForeground(WHITE);
        p.add(t,BorderLayout.WEST);
        JLabel clk=new JLabel();
        clk.setFont(FB); clk.setForeground(new Color(170,200,255));
        Thread th=new Thread(()->{
            while(true){
                String s=new SimpleDateFormat("EEE dd MMM yyyy   HH:mm:ss").format(new Date())+"  ";
                SwingUtilities.invokeLater(()->clk.setText(s));
                try{Thread.sleep(1000);}catch(Exception e){break;}
            }
        }); th.setDaemon(true); th.start();
        p.add(clk,BorderLayout.EAST);
        return p;
    }

    JPanel makeStatusBar(){
        JPanel p=new JPanel(new BorderLayout());
        p.setBackground(new Color(228,234,245));
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1,0,0,0,BORDER),new EmptyBorder(3,12,3,12)));
        p.setPreferredSize(new Dimension(0,26));
        lblStatus=new JLabel("  Ready");
        lblStatus.setFont(FS); lblStatus.setForeground(GREEN);
        p.add(lblStatus,BorderLayout.WEST);
        JLabel v=new JLabel("Retail Shop POS v2.0  ");
        v.setFont(FS); v.setForeground(MUTED);
        p.add(v,BorderLayout.EAST);
        return p;
    }

    JTabbedPane makeTabs(){
        JTabbedPane tabs=new JTabbedPane();
        tabs.setFont(FH);
        tabs.addTab("🛒  Point of Sale",    makePOSTab());
        tabs.addTab("📦  Inventory",         makeInventoryTab());
        tabs.addTab("📥  Stock Receiving",   makeReceivingTab());
        tabs.addTab("📋  Purchase Orders",   makePurchaseOrderTab());
        tabs.addTab("📊  Stock Movements",   makeMovementsTab());
        tabs.addTab("👥  Customers",         makeCustomersTab());
        tabs.addTab("🧾  Sales History",     makeSalesTab());
        return tabs;
    }

    // ══════════════════════════════════════════════════════════
    //  TAB 1 — POINT OF SALE
    // ══════════════════════════════════════════════════════════
    JPanel makePOSTab(){
        JPanel p=new JPanel(new BorderLayout(10,10));
        p.setBackground(BG); p.setBorder(new EmptyBorder(10,10,10,10));

        // ── LEFT: product browser ────────────────────────────
        JPanel left=new JPanel(new BorderLayout(0,6));
        left.setOpaque(false);

        // Search + customer bar
        JPanel topBar=new JPanel(new GridLayout(2,1,0,4));
        topBar.setOpaque(false);

        JPanel searchRow=new JPanel(new BorderLayout(6,0));
        searchRow.setOpaque(false);
        JLabel sl=label("🔍 Search (name / SKU / barcode):",FH);
        txtSearch=field();
        searchRow.add(sl,BorderLayout.WEST);
        searchRow.add(txtSearch,BorderLayout.CENTER);

        JPanel custRow=new JPanel(new BorderLayout(6,0));
        custRow.setOpaque(false);
        JLabel cl=label("👤 Customer phone/name:",FH);
        txtCustomerSearch=field();
        JButton btnFindCust=btn("Find",BLUE);
        lblCustomerInfo=new JLabel("No customer selected");
        lblCustomerInfo.setFont(FS); lblCustomerInfo.setForeground(MUTED);
        btnFindCust.addActionListener(e->findCustomer());
        JButton btnNewCust=btn("+ New",GREEN);
        btnNewCust.addActionListener(e->newCustomer());
        JPanel custCtrl=new JPanel(new FlowLayout(FlowLayout.LEFT,4,0));
        custCtrl.setOpaque(false);
        custCtrl.add(txtCustomerSearch); custCtrl.add(btnFindCust); custCtrl.add(btnNewCust);
        custCtrl.add(lblCustomerInfo);
        custRow.add(cl,BorderLayout.WEST);
        custRow.add(custCtrl,BorderLayout.CENTER);

        topBar.add(searchRow); topBar.add(custRow);
        left.add(topBar,BorderLayout.NORTH);

        productListModel=new DefaultListModel<>();
        productList=new JList<>(productListModel);
        productList.setFont(FB); productList.setFixedCellHeight(30);
        productList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        productList.setBorder(new EmptyBorder(4,8,4,8));
        refreshPOSList("");
        txtSearch.getDocument().addDocumentListener(new DocumentListener(){
            public void insertUpdate(DocumentEvent e){refreshPOSList(txtSearch.getText());}
            public void removeUpdate(DocumentEvent e){refreshPOSList(txtSearch.getText());}
            public void changedUpdate(DocumentEvent e){refreshPOSList(txtSearch.getText());}
        });
        productList.addMouseListener(new MouseAdapter(){
            public void mouseClicked(MouseEvent e){if(e.getClickCount()==2)addToCart();}
        });
        JScrollPane listScroll=scroll(productList);
        JButton btnAddCart=bigBtn("➕  Add to Cart  (or double-click row)",BLUE);
        btnAddCart.addActionListener(e->addToCart());

        left.add(listScroll,BorderLayout.CENTER);
        left.add(btnAddCart,BorderLayout.SOUTH);

        // ── RIGHT: cart + payment ────────────────────────────
        JPanel right=new JPanel(new BorderLayout(0,8));
        right.setOpaque(false);
        right.setPreferredSize(new Dimension(430,0));

        JLabel cartTitle=label("🛒  Current Cart",FH); cartTitle.setForeground(NAVY);

        String[] cc={"Product","SKU","Qty","Unit Price","Subtotal"};
        cartTM=new DefaultTableModel(cc,0){public boolean isCellEditable(int r,int c){return false;}};
        JTable cartTable=makeTable(cartTM);
        cartTable.getColumnModel().getColumn(0).setPreferredWidth(140);
        cartTable.getColumnModel().getColumn(1).setPreferredWidth(60);
        cartTable.getColumnModel().getColumn(2).setPreferredWidth(35);
        cartTable.getColumnModel().getColumn(3).setPreferredWidth(80);
        cartTable.getColumnModel().getColumn(4).setPreferredWidth(85);

        JButton btnRem=btn("🗑 Remove",RED);
        JButton btnClr=btn("✖ Clear",Color.GRAY);
        btnRem.addActionListener(e->removeFromCart(cartTable));
        btnClr.addActionListener(e->clearCart());
        JPanel cartBtns=new JPanel(new GridLayout(1,2,6,0));
        cartBtns.setOpaque(false);
        cartBtns.add(btnRem); cartBtns.add(btnClr);

        lblTotal=new JLabel("TOTAL:  KES 0.00");
        lblTotal.setFont(FBG); lblTotal.setForeground(GREEN);
        lblTotal.setHorizontalAlignment(SwingConstants.CENTER);

        lblPoints=new JLabel("Points: —");
        lblPoints.setFont(FS); lblPoints.setForeground(GOLD);
        lblPoints.setHorizontalAlignment(SwingConstants.CENTER);

        JButton btnChk=bigBtn("💳  CHECKOUT  /  COLLECT PAYMENT",GREEN);
        btnChk.setFont(new Font("Arial",Font.BOLD,15));
        btnChk.addActionListener(e->checkout());

        JPanel chkBox=new JPanel();
        chkBox.setLayout(new BoxLayout(chkBox,BoxLayout.Y_AXIS));
        chkBox.setBackground(new Color(230,248,236));
        chkBox.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(GREEN,1),new EmptyBorder(10,12,10,12)));
        chkBox.add(lblTotal);
        chkBox.add(lblPoints);
        chkBox.add(Box.createVerticalStrut(6));
        chkBox.add(btnChk);

        JPanel rightSouth=new JPanel(new BorderLayout(0,6));
        rightSouth.setOpaque(false);
        rightSouth.add(cartBtns,BorderLayout.NORTH);
        rightSouth.add(chkBox,BorderLayout.SOUTH);

        right.add(cartTitle,BorderLayout.NORTH);
        right.add(scroll(cartTable),BorderLayout.CENTER);
        right.add(rightSouth,BorderLayout.SOUTH);

        p.add(left,BorderLayout.CENTER);
        p.add(right,BorderLayout.EAST);
        return p;
    }

    // ══════════════════════════════════════════════════════════
    //  TAB 2 — INVENTORY (BACK OFFICE)
    // ══════════════════════════════════════════════════════════
    JPanel makeInventoryTab(){
        JPanel p=new JPanel(new BorderLayout(10,10));
        p.setBackground(BG); p.setBorder(new EmptyBorder(10,10,10,10));

        // Form
        JPanel form=new JPanel(new GridBagLayout());
        form.setBackground(PANEL);
        form.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(BORDER,1),new EmptyBorder(12,14,12,14)));

        GridBagConstraints g=new GridBagConstraints();
        g.insets=new Insets(4,6,4,6); g.fill=GridBagConstraints.HORIZONTAL;

        JTextField fSKU      =field(); JTextField fBarcode  =field();
        JTextField fName     =field(); JTextField fSupplier =field();
        JTextField fCost     =field(); JTextField fSell     =field();
        JTextField fStock    =field(); JTextField fReorder  =field();
        JTextField fExpiry   =field(); // dd/MM/yyyy or blank

        // Category dropdown
        JComboBox<Category> cbCat=new JComboBox<>();
        for(Category c:categories) cbCat.addItem(c);
        cbCat.setFont(FB);

        fExpiry.setToolTipText("dd/MM/yyyy or leave blank");

        int row=0;
        g.gridy=row++;
        addFR(form,g,"6-Digit Shop SKU:",fSKU,       "Manufacturer Barcode:",fBarcode);
        g.gridy=row++;
        addFR(form,g,"Product Name:",    fName,      "Category:",cbCat);
        g.gridy=row++;
        addFR(form,g,"Cost Price (KES):",fCost,      "Sell Price (KES):",fSell);
        g.gridy=row++;
        addFR(form,g,"Opening Stock:",   fStock,     "Reorder Level:",fReorder);
        g.gridy=row++;
        addFR(form,g,"Supplier:",        fSupplier,  "Expiry Date (dd/MM/yyyy):",fExpiry);

        JButton bAdd =btn("➕ Add Product",GREEN);
        JButton bUpd =btn("✏ Update Selected",BLUE);
        JButton bDel =btn("🗑 Delete",RED);
        JButton bDmg =btn("⚠ Mark Damaged",ORANGE);
        JButton bTkn =btn("📤 Mark Taken",new Color(100,60,160));

        g.gridy=row;
        g.gridx=0;g.gridwidth=1;form.add(bAdd,g);
        g.gridx=1;form.add(bUpd,g);
        g.gridx=2;form.add(bDel,g);
        g.gridx=3;form.add(bDmg,g);
        // taken on same row next col
        JPanel extraBtns=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));
        extraBtns.setOpaque(false);
        extraBtns.add(bTkn);
        g.gridy=row+1;g.gridx=0;g.gridwidth=4;form.add(extraBtns,g);

        // Table
        String[] cols={"SKU","Barcode","Name","Category","Cost","Sell Price",
                        "Stock","Received","Sold","Damaged","Taken","Reorder","Expiry","Status"};
        invTM=new DefaultTableModel(cols,0){public boolean isCellEditable(int r,int c){return false;}};
        JTable invTable=makeTable(invTM);
        int[]widths={65,90,170,90,75,80,50,60,50,60,50,55,85,80};
        for(int i=0;i<widths.length;i++) invTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        refreshInvTable();

        // Click → fill form
        invTable.addMouseListener(new MouseAdapter(){
            public void mouseClicked(MouseEvent e){
                int r=invTable.getSelectedRow(); if(r<0)return;
                String sku=invTM.getValueAt(r,0).toString();
                Product pr=findBySKU(sku); if(pr==null)return;
                fSKU.setText(pr.sku); fBarcode.setText(pr.barcode);
                fName.setText(pr.name); fSupplier.setText(pr.supplier);
                fCost.setText(String.valueOf(pr.costPrice));
                fSell.setText(String.valueOf(pr.sellPrice));
                fStock.setText(String.valueOf(pr.stock));
                fReorder.setText(String.valueOf(pr.reorderLevel));
                fExpiry.setText(pr.expiry!=null?dOnly.format(pr.expiry):"");
                for(int i=0;i<cbCat.getItemCount();i++)
                    if(cbCat.getItemAt(i).id.equals(pr.categoryId)){cbCat.setSelectedIndex(i);break;}
            }
        });

        bAdd.addActionListener(e->{
            try{
                String sku=fSKU.getText().trim();
                if(sku.isEmpty()||sku.length()!=6){status("SKU must be exactly 6 digits");return;}
                if(!sku.matches("\\d{6}")){status("SKU must be 6 numeric digits");return;}
                if(findBySKU(sku)!=null){status("SKU already exists");return;}
                Category cat=(Category)cbCat.getSelectedItem();
                Product pr=new Product(sku,fBarcode.getText().trim(),fName.getText().trim(),
                    cat!=null?cat.id:"",
                    Double.parseDouble(fCost.getText().trim()),
                    Double.parseDouble(fSell.getText().trim()),
                    Integer.parseInt(fStock.getText().trim()),
                    fSupplier.getText().trim(),
                    Integer.parseInt(fReorder.getText().trim()));
                String exp=fExpiry.getText().trim();
                if(!exp.isEmpty()) try{pr.expiry=dOnly.parse(exp);}catch(Exception ex){pr.expiry=null;}
                products.add(pr);
                logMovement(pr.sku,"Opening Stock",pr.stock,"Initial stock entry",currentCashier);
                refreshInvTable(); refreshPOSList(txtSearch.getText());
                status("Product added: "+pr.name+" [SKU: "+pr.sku+"]");
            }catch(Exception ex){status("Error: check all fields are filled correctly");}
        });

        bUpd.addActionListener(e->{
            int r=invTable.getSelectedRow(); if(r<0){status("Select a product first");return;}
            String sku=invTM.getValueAt(r,0).toString();
            Product pr=findBySKU(sku); if(pr==null)return;
            try{
                pr.barcode=fBarcode.getText().trim(); pr.name=fName.getText().trim();
                pr.supplier=fSupplier.getText().trim();
                pr.costPrice=Double.parseDouble(fCost.getText().trim());
                pr.sellPrice=Double.parseDouble(fSell.getText().trim());
                pr.reorderLevel=Integer.parseInt(fReorder.getText().trim());
                Category cat=(Category)cbCat.getSelectedItem();
                if(cat!=null) pr.categoryId=cat.id;
                String exp=fExpiry.getText().trim();
                if(!exp.isEmpty()) try{pr.expiry=dOnly.parse(exp);}catch(Exception ex){pr.expiry=null;}
                else pr.expiry=null;
                refreshInvTable(); refreshPOSList(txtSearch.getText());
                status("Updated: "+pr.name);
            }catch(Exception ex){status("Error updating — check price/stock values");}
        });

        bDel.addActionListener(e->{
            int r=invTable.getSelectedRow(); if(r<0){status("Select product");return;}
            String sku=invTM.getValueAt(r,0).toString();
            if(confirm("Delete this product?")){
                products.removeIf(pr->pr.sku.equals(sku));
                refreshInvTable(); refreshPOSList(txtSearch.getText());
                status("Product deleted");
            }
        });

        bDmg.addActionListener(e->{
            int r=invTable.getSelectedRow(); if(r<0){status("Select product");return;}
            String sku=invTM.getValueAt(r,0).toString();
            Product pr=findBySKU(sku); if(pr==null)return;
            String qStr=JOptionPane.showInputDialog(this,"Units damaged?","Damage",JOptionPane.PLAIN_MESSAGE);
            if(qStr==null)return;
            try{
                int qty=Integer.parseInt(qStr.trim());
                if(qty>pr.stock){status("Cannot damage more than stock");return;}
                String note=JOptionPane.showInputDialog(this,"Reason (optional):","",JOptionPane.PLAIN_MESSAGE);
                pr.stock-=qty; pr.damaged+=qty;
                logMovement(sku,"Damaged",-qty,note==null?"":note,currentCashier);
                refreshInvTable(); status("Marked "+qty+" units damaged for "+pr.name);
            }catch(NumberFormatException ex){status("Invalid quantity");}
        });

        bTkn.addActionListener(e->{
            int r=invTable.getSelectedRow(); if(r<0){status("Select product");return;}
            String sku=invTM.getValueAt(r,0).toString();
            Product pr=findBySKU(sku); if(pr==null)return;
            String qStr=JOptionPane.showInputDialog(this,"Units taken/used internally?","Taken",JOptionPane.PLAIN_MESSAGE);
            if(qStr==null)return;
            try{
                int qty=Integer.parseInt(qStr.trim());
                if(qty>pr.stock){status("Cannot take more than stock");return;}
                String note=JOptionPane.showInputDialog(this,"Reason:","",JOptionPane.PLAIN_MESSAGE);
                pr.stock-=qty; pr.taken+=qty;
                logMovement(sku,"Taken",-qty,note==null?"":note,currentCashier);
                refreshInvTable(); status("Marked "+qty+" units taken for "+pr.name);
            }catch(NumberFormatException ex){status("Invalid quantity");}
        });

        p.add(form,BorderLayout.NORTH);
        p.add(scroll(invTable),BorderLayout.CENTER);

        // Category manager button
        JButton btnCats=btn("⚙ Manage Categories",NAVY);
        btnCats.addActionListener(e->manageCategoriesDialog(cbCat));
        JPanel south=new JPanel(new FlowLayout(FlowLayout.LEFT));
        south.setOpaque(false); south.add(btnCats);
        p.add(south,BorderLayout.SOUTH);
        return p;
    }

    // ══════════════════════════════════════════════════════════
    //  TAB 3 — STOCK RECEIVING
    // ══════════════════════════════════════════════════════════
    JPanel makeReceivingTab(){
        JPanel p=new JPanel(new BorderLayout(10,10));
        p.setBackground(BG); p.setBorder(new EmptyBorder(10,10,10,10));

        JPanel form=new JPanel(new GridBagLayout());
        form.setBackground(PANEL);
        form.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(BORDER,1),new EmptyBorder(12,14,12,14)));

        GridBagConstraints g=new GridBagConstraints();
        g.insets=new Insets(5,6,5,6); g.fill=GridBagConstraints.HORIZONTAL;

        JTextField fSKU=field(); JTextField fQty=field();
        JTextField fNote=field(); fNote.setToolTipText("e.g. Invoice #1234");
        JLabel lblProd=new JLabel("—"); lblProd.setFont(FB); lblProd.setForeground(BLUE);

        fSKU.getDocument().addDocumentListener(new DocumentListener(){
            public void insertUpdate(DocumentEvent e){lookupSKU(fSKU,lblProd);}
            public void removeUpdate(DocumentEvent e){lookupSKU(fSKU,lblProd);}
            public void changedUpdate(DocumentEvent e){}
        });

        g.gridy=0;
        g.gridx=0;g.weightx=0;form.add(label("6-Digit Shop SKU:",FH),g);
        g.gridx=1;g.weightx=1;form.add(fSKU,g);
        g.gridx=2;g.weightx=0;form.add(label("Product Found:",FH),g);
        g.gridx=3;g.weightx=2;form.add(lblProd,g);
        g.gridy=1;
        g.gridx=0;g.weightx=0;form.add(label("Quantity Received:",FH),g);
        g.gridx=1;g.weightx=1;form.add(fQty,g);
        g.gridx=2;g.weightx=0;form.add(label("Note / Invoice:",FH),g);
        g.gridx=3;g.weightx=2;form.add(fNote,g);

        JButton bRcv=btn("📥  Receive Stock",GREEN);
        g.gridy=2;g.gridx=1;g.weightx=1;form.add(bRcv,g);

        bRcv.addActionListener(e->{
            String sku=fSKU.getText().trim();
            Product pr=findBySKU(sku);
            if(pr==null){status("SKU not found");return;}
            try{
                int qty=Integer.parseInt(fQty.getText().trim());
                if(qty<=0){status("Quantity must be > 0");return;}
                pr.stock+=qty; pr.received+=qty;
                logMovement(sku,"Received",qty,fNote.getText().trim(),currentCashier);
                refreshInvTable(); refreshPOSList(txtSearch.getText());
                fSKU.setText(""); fQty.setText(""); fNote.setText(""); lblProd.setText("—");
                status("Received "+qty+" units of "+pr.name);
            }catch(NumberFormatException ex){status("Invalid quantity");}
        });

        // Movement log filtered to Received
        String[]mc={"Date","SKU","Product","Type","Qty","Note","Cashier"};
        movTM=new DefaultTableModel(mc,0){public boolean isCellEditable(int r,int c){return false;}};
        JTable movTable=makeTable(movTM);
        int[]mw={120,60,160,90,50,160,90};
        for(int i=0;i<mw.length;i++) movTable.getColumnModel().getColumn(i).setPreferredWidth(mw[i]);

        // Refresh movements table periodically
        javax.swing.Timer tmr=new javax.swing.Timer(1500,ev->refreshMovTable());
        tmr.start();

        p.add(form,BorderLayout.NORTH);
        p.add(scroll(movTable),BorderLayout.CENTER);
        return p;
    }

    // ══════════════════════════════════════════════════════════
    //  TAB 4 — PURCHASE ORDERS
    // ══════════════════════════════════════════════════════════
    JPanel makePurchaseOrderTab(){
        JPanel p=new JPanel(new BorderLayout(10,10));
        p.setBackground(BG); p.setBorder(new EmptyBorder(10,10,10,10));

        JPanel top=new JPanel(new BorderLayout(8,8));
        top.setOpaque(false);

        JPanel form=new JPanel(new GridBagLayout());
        form.setBackground(PANEL);
        form.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(BORDER,1),new EmptyBorder(12,14,12,14)));
        GridBagConstraints g=new GridBagConstraints();
        g.insets=new Insets(5,6,5,6); g.fill=GridBagConstraints.HORIZONTAL;

        JTextField fSupplier=field(); JTextField fSKU=field();
        JTextField fQty=field();      JTextField fCost=field();
        JLabel lblProd=new JLabel("—"); lblProd.setFont(FB); lblProd.setForeground(BLUE);
        fSKU.getDocument().addDocumentListener(new DocumentListener(){
            public void insertUpdate(DocumentEvent e){lookupSKU(fSKU,lblProd);}
            public void removeUpdate(DocumentEvent e){lookupSKU(fSKU,lblProd);}
            public void changedUpdate(DocumentEvent e){}
        });

        DefaultTableModel linesTM=new DefaultTableModel(
            new String[]{"SKU","Product","Qty","Unit Cost","Line Total"},0){
            public boolean isCellEditable(int r,int c){return false;}};
        JTable linesTable=makeTable(linesTM);

        g.gridy=0;
        g.gridx=0;g.weightx=0;form.add(label("Supplier:",FH),g);
        g.gridx=1;g.weightx=2;form.add(fSupplier,g);
        g.gridy=1;
        g.gridx=0;g.weightx=0;form.add(label("SKU:",FH),g);
        g.gridx=1;g.weightx=1;form.add(fSKU,g);
        g.gridx=2;g.weightx=0;form.add(lblProd,g);
        g.gridy=2;
        g.gridx=0;g.weightx=0;form.add(label("Qty:",FH),g);
        g.gridx=1;g.weightx=1;form.add(fQty,g);
        g.gridx=2;g.weightx=0;form.add(label("Unit Cost:",FH),g);
        g.gridx=3;g.weightx=1;form.add(fCost,g);

        JButton bAddLine=btn("+ Add Line",BLUE);
        JButton bCreate=btn("✅ Create Order",GREEN);
        JButton bReceive=btn("📥 Mark as Received",ORANGE);
        g.gridy=3;g.gridx=1;form.add(bAddLine,g);
        g.gridx=2;form.add(bCreate,g);
        g.gridx=3;form.add(bReceive,g);

        bAddLine.addActionListener(e->{
            String sku=fSKU.getText().trim();
            Product pr=findBySKU(sku);
            if(pr==null){status("SKU not found");return;}
            try{
                int qty=Integer.parseInt(fQty.getText().trim());
                double cost=Double.parseDouble(fCost.getText().trim());
                linesTM.addRow(new Object[]{sku,pr.name,qty,
                    money.format(cost),money.format(qty*cost)});
                fSKU.setText(""); fQty.setText(""); fCost.setText(""); lblProd.setText("—");
            }catch(NumberFormatException ex){status("Invalid qty/cost");}
        });

        bCreate.addActionListener(e->{
            if(linesTM.getRowCount()==0){status("Add at least one line");return;}
            String sup=fSupplier.getText().trim();
            if(sup.isEmpty()){status("Enter supplier name");return;}
            PurchaseOrder po=new PurchaseOrder("PO-"+(++poSeq),sup,currentCashier);
            double total=0;
            for(int r=0;r<linesTM.getRowCount();r++){
                String[] line={linesTM.getValueAt(r,0).toString(),
                    linesTM.getValueAt(r,1).toString(),
                    linesTM.getValueAt(r,2).toString(),
                    linesTM.getValueAt(r,3).toString()};
                po.lines.add(line);
                total+=Double.parseDouble(linesTM.getValueAt(r,2).toString())*
                       parseD(linesTM.getValueAt(r,3).toString());
            }
            po.total=total;
            orders.add(po);
            refreshOrderTable();
            linesTM.setRowCount(0);
            fSupplier.setText("");
            status("Purchase order "+po.id+" created for "+sup);
        });

        // Orders table
        String[]oc={"Order #","Supplier","Date","Lines","Total (KES)","Status","Cashier"};
        orderTM=new DefaultTableModel(oc,0){public boolean isCellEditable(int r,int c){return false;}};
        JTable ordTable=makeTable(orderTM);

        bReceive.addActionListener(e->{
            int r=ordTable.getSelectedRow(); if(r<0){status("Select an order");return;}
            String oid=orderTM.getValueAt(r,0).toString();
            PurchaseOrder po=orders.stream().filter(o->o.id.equals(oid)).findFirst().orElse(null);
            if(po==null)return;
            if("Received".equals(po.status)){status("Already received");return;}
            if(confirm("Mark "+po.id+" as received and update stock?")){
                for(String[] line:po.lines){
                    Product pr=findBySKU(line[0]);
                    if(pr!=null){
                        int qty=Integer.parseInt(line[2]);
                        pr.stock+=qty; pr.received+=qty;
                        logMovement(pr.sku,"PO Received",qty,"Order: "+po.id,currentCashier);
                    }
                }
                po.status="Received";
                refreshOrderTable(); refreshInvTable();
                status("Order "+po.id+" received and stock updated");
            }
        });

        top.add(form,BorderLayout.NORTH);
        top.add(scroll(linesTable),BorderLayout.CENTER);

        p.add(top,BorderLayout.NORTH);
        p.add(scroll(ordTable),BorderLayout.CENTER);
        return p;
    }

    // ══════════════════════════════════════════════════════════
    //  TAB 5 — STOCK MOVEMENTS
    // ══════════════════════════════════════════════════════════
    JPanel makeMovementsTab(){
        JPanel p=new JPanel(new BorderLayout(10,10));
        p.setBackground(BG); p.setBorder(new EmptyBorder(10,10,10,10));
        JLabel hdr=label("📊  All Stock Movements  (Sales · Receiving · Damaged · Taken · PO)",FH);
        hdr.setForeground(NAVY);

        String[]mc={"Date","SKU","Product","Type","Qty","Note","Cashier"};
        DefaultTableModel allMovTM=new DefaultTableModel(mc,0){
            public boolean isCellEditable(int r,int c){return false;}};
        JTable movTable=makeTable(allMovTM);
        int[]mw={130,60,180,90,50,200,90};
        for(int i=0;i<mw.length;i++) movTable.getColumnModel().getColumn(i).setPreferredWidth(mw[i]);

        javax.swing.Timer tmr=new javax.swing.Timer(1500,ev->{
            allMovTM.setRowCount(0);
            for(StockMovement m:movements){
                Product pr=findBySKU(m.productSku);
                allMovTM.addRow(new Object[]{sdf.format(m.date),m.productSku,
                    pr!=null?pr.name:"—",m.type,m.qty,m.note,m.cashier});
            }
        }); tmr.start();

        p.add(hdr,BorderLayout.NORTH);
        p.add(scroll(movTable),BorderLayout.CENTER);
        return p;
    }

    // ══════════════════════════════════════════════════════════
    //  TAB 6 — CUSTOMERS & LOYALTY
    // ══════════════════════════════════════════════════════════
    JPanel makeCustomersTab(){
        JPanel p=new JPanel(new BorderLayout(10,10));
        p.setBackground(BG); p.setBorder(new EmptyBorder(10,10,10,10));

        JPanel form=new JPanel(new GridBagLayout());
        form.setBackground(PANEL);
        form.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(BORDER,1),new EmptyBorder(12,14,12,14)));
        GridBagConstraints g=new GridBagConstraints();
        g.insets=new Insets(5,6,5,6); g.fill=GridBagConstraints.HORIZONTAL;

        JTextField fCName=field(); JTextField fPhone=field();
        g.gridy=0;
        g.gridx=0;g.weightx=0;form.add(label("Customer Name:",FH),g);
        g.gridx=1;g.weightx=1;form.add(fCName,g);
        g.gridx=2;g.weightx=0;form.add(label("Phone:",FH),g);
        g.gridx=3;g.weightx=1;form.add(fPhone,g);

        JButton bAdd=btn("➕ Add Customer",GREEN);
        g.gridy=1;g.gridx=1;form.add(bAdd,g);

        String[]cc={"ID","Name","Phone","Points","Total Spent (KES)"};
        custTM=new DefaultTableModel(cc,0){public boolean isCellEditable(int r,int c){return false;}};
        JTable custTable=makeTable(custTM);
        refreshCustTable();

        bAdd.addActionListener(e->{
            String name=fCName.getText().trim(), phone=fPhone.getText().trim();
            if(name.isEmpty()||phone.isEmpty()){status("Name and phone required");return;}
            String cid="C"+String.format("%04d",custSeq++);
            customers.add(new Customer(cid,name,phone));
            refreshCustTable(); fCName.setText(""); fPhone.setText("");
            status("Customer added: "+name);
        });

        p.add(form,BorderLayout.NORTH);
        p.add(scroll(custTable),BorderLayout.CENTER);
        return p;
    }

    // ══════════════════════════════════════════════════════════
    //  TAB 7 — SALES HISTORY
    // ══════════════════════════════════════════════════════════
    JPanel makeSalesTab(){
        JPanel p=new JPanel(new BorderLayout(10,10));
        p.setBackground(BG); p.setBorder(new EmptyBorder(10,10,10,10));
        JLabel hdr=label("🧾  Sales History",FH); hdr.setForeground(NAVY);

        String[]sc={"Receipt","Date","Customer","Items","Total (KES)","Cash","Change","Pts Earned","Pts Used","Cashier"};
        saleTM=new DefaultTableModel(sc,0){public boolean isCellEditable(int r,int c){return false;}};
        JTable saleTable=makeTable(saleTM);
        int[]sw={85,130,100,50,90,90,80,75,70,90};
        for(int i=0;i<sw.length;i++) saleTable.getColumnModel().getColumn(i).setPreferredWidth(sw[i]);

        p.add(hdr,BorderLayout.NORTH);
        p.add(scroll(saleTable),BorderLayout.CENTER);
        return p;
    }

    // ══════════════════════════════════════════════════════════
    //  POS LOGIC
    // ══════════════════════════════════════════════════════════
    void refreshPOSList(String q){
        productListModel.clear();
        String ql=q.toLowerCase().trim();
        for(Product pr:products){
            if(ql.isEmpty()||pr.name.toLowerCase().contains(ql)
                ||pr.sku.contains(ql)||pr.barcode.toLowerCase().contains(ql)
                ||(pr.categoryId!=null&&catName(pr.categoryId).toLowerCase().contains(ql))){
                String warn=pr.stock<=0?" ❌ OUT":"";
                productListModel.addElement(
                    "["+pr.sku+"] "+pr.name
                    +"   ("+catName(pr.categoryId)+")"
                    +"   KES "+money.format(pr.sellPrice)
                    +"   Stock:"+pr.stock+warn);
            }
        }
    }

    Product posProductAt(int idx){
        String ql=txtSearch.getText().toLowerCase().trim();
        int n=0;
        for(Product pr:products){
            if(ql.isEmpty()||pr.name.toLowerCase().contains(ql)
                ||pr.sku.contains(ql)||pr.barcode.toLowerCase().contains(ql)
                ||(pr.categoryId!=null&&catName(pr.categoryId).toLowerCase().contains(ql))){
                if(n==idx)return pr; n++;
            }
        }
        return null;
    }

    void addToCart(){
        int idx=productList.getSelectedIndex();
        if(idx<0){status("Select a product first");return;}
        Product pr=posProductAt(idx);
        if(pr==null)return;
        if(pr.stock<=0){status("❌ Out of stock: "+pr.name);return;}

        JSpinner spin=new JSpinner(new SpinnerNumberModel(1,1,pr.stock,1));
        spin.setFont(FB);
        int ok=JOptionPane.showConfirmDialog(this,
            new Object[]{"Product: "+pr.name+" [SKU: "+pr.sku+"]",
                "Sell Price: KES "+money.format(pr.sellPrice),
                "Available Stock: "+pr.stock,"Quantity:",spin},
            "Add to Cart",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);
        if(ok!=JOptionPane.OK_OPTION)return;
        int qty=(Integer)spin.getValue();
        for(CartItem ci:cart){
            if(ci.p.sku.equals(pr.sku)){
                if(ci.qty+qty>pr.stock){status("Not enough stock");return;}
                ci.qty+=qty; refreshCartTable(); return;
            }
        }
        cart.add(new CartItem(pr,qty));
        refreshCartTable();
        status("Added: "+pr.name+" x"+qty);
    }

    void removeFromCart(JTable t){
        int r=t.getSelectedRow(); if(r<0){status("Select item to remove");return;}
        cart.remove(r); refreshCartTable(); status("Item removed");
    }

    void clearCart(){
        if(cart.isEmpty())return;
        if(confirm("Clear cart?")){cart.clear();refreshCartTable();selectedCustomer=null;
        lblCustomerInfo.setText("No customer selected");status("Cart cleared");}
    }

    void refreshCartTable(){
        cartTM.setRowCount(0);
        double total=0;
        for(CartItem ci:cart){
            double sub=ci.subtotal(); total+=sub;
            cartTM.addRow(new Object[]{ci.p.name,ci.p.sku,ci.qty,
                "KES "+money.format(ci.p.sellPrice),"KES "+money.format(sub)});
        }
        lblTotal.setText("TOTAL:  KES "+money.format(total));
        // Points preview
        if(selectedCustomer!=null&&total>=100){
            double pts=Math.floor(total/100)*POINTS_PER_100;
            lblPoints.setText("Will earn "+((int)pts)+" pts  |  Balance: "+selectedCustomer.points+" pts");
        } else {
            lblPoints.setText(total>=100?"Points: attach customer to earn":"Points earned on purchases ≥ KES 100");
        }
    }

    void findCustomer(){
        String q=txtCustomerSearch.getText().trim().toLowerCase();
        if(q.isEmpty()){status("Enter phone or name");return;}
        Customer found=null;
        for(Customer c:customers){
            if(c.phone.contains(q)||c.name.toLowerCase().contains(q)){found=c;break;}
        }
        if(found==null){status("Customer not found — use + New to register");return;}
        selectedCustomer=found;
        lblCustomerInfo.setText("✅ "+found.name+"  |  Pts: "+found.points
            +"  |  Spent: KES "+money.format(found.totalSpent));
        refreshCartTable();
        status("Customer selected: "+found.name);
    }

    void newCustomer(){
        JTextField fn=field(), fp=field();
        int ok=JOptionPane.showConfirmDialog(this,
            new Object[]{label("Name:",FB),fn,label("Phone:",FB),fp},
            "New Customer",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);
        if(ok!=JOptionPane.OK_OPTION)return;
        String name=fn.getText().trim(), phone=fp.getText().trim();
        if(name.isEmpty()||phone.isEmpty()){status("Name and phone required");return;}
        String cid="C"+String.format("%04d",custSeq++);
        Customer c=new Customer(cid,name,phone);
        customers.add(c);
        selectedCustomer=c;
        lblCustomerInfo.setText("✅ "+c.name+"  |  Pts: 0  |  New customer");
        refreshCustTable();
        refreshCartTable();
        status("New customer registered: "+name);
    }

    void checkout(){
        if(cart.isEmpty()){status("Cart is empty");return;}
        double total=0;
        for(CartItem ci:cart) total+=ci.subtotal();

        // Points redemption
        double pointsToRedeem=0;
        double discountFromPoints=0;
        if(selectedCustomer!=null&&selectedCustomer.points>0){
            int ok=JOptionPane.showConfirmDialog(this,
                selectedCustomer.name+" has "+selectedCustomer.points+" loyalty points"
                +" (worth KES "+money.format(selectedCustomer.points*POINT_VALUE)+").\n"
                +"Redeem points for a discount?",
                "Loyalty Points",JOptionPane.YES_NO_OPTION);
            if(ok==JOptionPane.YES_OPTION){
                String pStr=JOptionPane.showInputDialog(this,
                    "Points to redeem (max "+selectedCustomer.points+"):",
                    "Redeem",JOptionPane.PLAIN_MESSAGE);
                if(pStr!=null&&!pStr.trim().isEmpty()){
                    try{
                        pointsToRedeem=Math.min(Integer.parseInt(pStr.trim()),selectedCustomer.points);
                        discountFromPoints=pointsToRedeem*POINT_VALUE;
                    }catch(NumberFormatException ex){}
                }
            }
        }

        double payable=Math.max(0,total-discountFromPoints);
        String input=JOptionPane.showInputDialog(this,
            "Subtotal:          KES "+money.format(total)
            +(discountFromPoints>0?"\nPoints Discount:   KES -"+money.format(discountFromPoints):"")
            +"\n────────────────────────────"
            +"\nAMOUNT DUE:        KES "+money.format(payable)
            +"\n\nCash Received (KES):",
            "Checkout",JOptionPane.PLAIN_MESSAGE);
        if(input==null||input.trim().isEmpty())return;

        double cash;
        try{cash=Double.parseDouble(input.trim());}
        catch(NumberFormatException e){status("Invalid amount");return;}
        if(cash<payable){
            JOptionPane.showMessageDialog(this,
                "Insufficient!\nShortfall: KES "+money.format(payable-cash),
                "Error",JOptionPane.ERROR_MESSAGE);
            return;
        }
        double change=cash-payable;

        // Points earned (1 per KES 100 on amount paid before discount)
        double ptsEarned=total>=100?Math.floor(total/100)*POINTS_PER_100:0;

        // Commit
        String rno="RCP-"+(++receiptSeq);
        String date=sdf.format(new Date());
        int totalItems=0;
        List<CartItem> soldItems=new ArrayList<>(cart);
        for(CartItem ci:cart){
            ci.p.stock-=ci.qty;
            ci.p.sold+=ci.qty;
            totalItems+=ci.qty;
            logMovement(ci.p.sku,"Sale",-ci.qty,"Receipt:"+rno,currentCashier);
        }

        // Update customer
        String custId="—";
        if(selectedCustomer!=null){
            custId=selectedCustomer.id;
            selectedCustomer.points+=(int)ptsEarned;
            selectedCustomer.points-=(int)pointsToRedeem;
            if(selectedCustomer.points<0)selectedCustomer.points=0;
            selectedCustomer.totalSpent+=total;
            refreshCustTable();
        }

        // Record sale
        SaleRecord sr=new SaleRecord(rno,custId,currentCashier,new Date(),soldItems,
            total,cash,change,ptsEarned,pointsToRedeem);
        sales.add(sr);
        saleTM.addRow(new Object[]{rno,date,custId,totalItems,
            "KES "+money.format(total),"KES "+money.format(cash),
            "KES "+money.format(change),(int)ptsEarned,(int)pointsToRedeem,currentCashier});

        // Receipt
        printReceipt(sr,discountFromPoints,payable);

        cart.clear(); refreshCartTable(); refreshInvTable();
        refreshPOSList(txtSearch.getText());
        selectedCustomer=null;
        lblCustomerInfo.setText("No customer selected");
        status("Sale complete — "+rno+"  Change: KES "+money.format(change));
    }

    void printReceipt(SaleRecord sr,double discount,double payable){
        StringBuilder sb=new StringBuilder();
        sb.append("==========================================\n");
        sb.append("              RETAIL SHOP\n");
        sb.append("==========================================\n");
        sb.append(String.format("Receipt : %s\n",sr.receiptNo));
        sb.append(String.format("Date    : %s\n",sdf.format(sr.date)));
        sb.append(String.format("Cashier : %s\n",sr.cashier));
        if(!"—".equals(sr.customerId)){
            Customer c=customers.stream().filter(x->x.id.equals(sr.customerId)).findFirst().orElse(null);
            if(c!=null) sb.append(String.format("Customer: %s (%s)\n",c.name,c.phone));
        }
        sb.append("------------------------------------------\n");
        sb.append(String.format("%-6s %-20s %4s %10s\n","SKU","ITEM","QTY","SUBTOTAL"));
        sb.append("------------------------------------------\n");
        for(CartItem ci:sr.items)
            sb.append(String.format("%-6s %-20s %4d  KES%8s\n",
                ci.p.sku,trunc(ci.p.name,20),ci.qty,money.format(ci.subtotal())));
        sb.append("==========================================\n");
        sb.append(String.format("%-30s KES%8s\n","SUBTOTAL:",money.format(sr.total)));
        if(discount>0)
            sb.append(String.format("%-30s KES%8s\n","Points Discount:",money.format(discount)));
        sb.append(String.format("%-30s KES%8s\n","AMOUNT DUE:",money.format(payable)));
        sb.append(String.format("%-30s KES%8s\n","CASH RECEIVED:",money.format(sr.cash)));
        sb.append(String.format("%-30s KES%8s\n","CHANGE:",money.format(sr.change)));
        if(sr.pointsEarned>0)
            sb.append(String.format("\nPoints Earned  : %d\n",(int)sr.pointsEarned));
        if(sr.pointsRedeemed>0)
            sb.append(String.format("Points Redeemed: %d\n",(int)sr.pointsRedeemed));
        if(!"—".equals(sr.customerId)){
            Customer c=customers.stream().filter(x->x.id.equals(sr.customerId)).findFirst().orElse(null);
            if(c!=null) sb.append(String.format("Points Balance : %d\n",c.points));
        }
        sb.append("==========================================\n");
        sb.append("   Thank you for shopping with us!\n");
        sb.append("==========================================\n");
        JTextArea ta=new JTextArea(sb.toString());
        ta.setFont(FC); ta.setEditable(false);
        JScrollPane sp=new JScrollPane(ta);
        sp.setPreferredSize(new Dimension(440,420));
        JOptionPane.showMessageDialog(this,sp,"Receipt — "+sr.receiptNo,JOptionPane.PLAIN_MESSAGE);
    }

    // ══════════════════════════════════════════════════════════
    //  HELPERS
    // ══════════════════════════════════════════════════════════
    void lookupSKU(JTextField fSKU,JLabel lbl){
        Product pr=findBySKU(fSKU.getText().trim());
        lbl.setText(pr!=null?pr.name+" (Stock:"+pr.stock+")":"— not found");
        lbl.setForeground(pr!=null?BLUE:RED);
    }

    Product findBySKU(String sku){
        for(Product pr:products) if(pr.sku.equals(sku))return pr;
        return null;
    }

    String catName(String id){
        for(Category c:categories) if(c.id.equals(id))return c.name;
        return id==null?"":id;
    }

    void logMovement(String sku,String type,int qty,String note,String cashier){
        movements.add(new StockMovement(sku,type,qty,note,cashier));
    }

    void refreshInvTable(){
        invTM.setRowCount(0);
        for(Product pr:products){
            invTM.addRow(new Object[]{pr.sku,pr.barcode,pr.name,catName(pr.categoryId),
                money.format(pr.costPrice),money.format(pr.sellPrice),
                pr.stock,pr.received,pr.sold,pr.damaged,pr.taken,pr.reorderLevel,
                pr.expiry!=null?dOnly.format(pr.expiry):"—",pr.stockStatus()});
        }
    }

    void refreshMovTable(){
        if(movTM==null)return;
        movTM.setRowCount(0);
        for(StockMovement m:movements){
            Product pr=findBySKU(m.productSku);
            movTM.addRow(new Object[]{sdf.format(m.date),m.productSku,
                pr!=null?pr.name:"—",m.type,m.qty,m.note,m.cashier});
        }
    }

    void refreshOrderTable(){
        if(orderTM==null)return;
        orderTM.setRowCount(0);
        for(PurchaseOrder po:orders){
            orderTM.addRow(new Object[]{po.id,po.supplier,dOnly.format(po.orderDate),
                po.lines.size(),money.format(po.total),po.status,po.cashier});
        }
    }

    void refreshCustTable(){
        if(custTM==null)return;
        custTM.setRowCount(0);
        for(Customer c:customers)
            custTM.addRow(new Object[]{c.id,c.name,c.phone,c.points,money.format(c.totalSpent)});
    }

    void manageCategoriesDialog(JComboBox<Category> cbCat){
        JPanel dp=new JPanel(new BorderLayout(6,6));
        DefaultListModel<String> dlm=new DefaultListModel<>();
        for(Category c:categories) dlm.addElement(c.id+" — "+c.name);
        JList<String> list=new JList<>(dlm);
        JTextField tfNew=new JTextField();
        JButton bAdd=btn("Add",GREEN);
        JButton bDel=btn("Delete",RED);
        bAdd.addActionListener(ev->{
            String n=tfNew.getText().trim();
            if(n.isEmpty())return;
            String cid="CAT"+(categories.size()+1);
            Category cat=new Category(cid,n);
            categories.add(cat);
            dlm.addElement(cid+" — "+n);
            cbCat.addItem(cat);
            tfNew.setText("");
        });
        bDel.addActionListener(ev->{
            int idx=list.getSelectedIndex();
            if(idx<0)return;
            Category c=categories.remove(idx);
            dlm.remove(idx);
            for(int i=0;i<cbCat.getItemCount();i++)
                if(cbCat.getItemAt(i).id.equals(c.id)){cbCat.removeItemAt(i);break;}
        });
        JPanel row=new JPanel(new BorderLayout(4,0));
        row.add(tfNew,BorderLayout.CENTER);
        row.add(bAdd,BorderLayout.EAST);
        dp.add(new JScrollPane(list),BorderLayout.CENTER);
        dp.add(row,BorderLayout.SOUTH);
        dp.add(bDel,BorderLayout.EAST);
        dp.setPreferredSize(new Dimension(340,260));
        JOptionPane.showMessageDialog(this,dp,"Manage Categories",JOptionPane.PLAIN_MESSAGE);
    }

    // ── Swing helpers ─────────────────────────────────────────
    JTable makeTable(DefaultTableModel tm){
        JTable t=new JTable(tm){
            public Component prepareRenderer(TableCellRenderer r,int row,int col){
                Component c=super.prepareRenderer(r,row,col);
                if(!isRowSelected(row)) c.setBackground(row%2==0?WHITE:STRIPE);
                return c;
            }
        };
        t.setFont(FB); t.setRowHeight(25);
        t.getTableHeader().setFont(FH);
        t.getTableHeader().setBackground(NAVY);
        t.getTableHeader().setForeground(WHITE);
        t.setSelectionBackground(BLUE);
        t.setSelectionForeground(WHITE);
        t.setGridColor(BORDER);
        t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        return t;
    }

    JScrollPane scroll(Component c){
        JScrollPane sp=new JScrollPane(c);
        sp.setBorder(new LineBorder(BORDER,1));
        return sp;
    }

    JButton btn(String text,Color bg){
        JButton b=new JButton(text);
        b.setFont(FB); b.setBackground(bg); b.setForeground(WHITE);
        b.setFocusPainted(false); b.setBorderPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    JButton bigBtn(String text,Color bg){
        JButton b=btn(text,bg); b.setFont(FH);
        b.setPreferredSize(new Dimension(Integer.MAX_VALUE,36));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE,36));
        return b;
    }

    JTextField field(){
        JTextField f=new JTextField();
        f.setFont(FB); f.setPreferredSize(new Dimension(160,28));
        f.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(BORDER,1),new EmptyBorder(3,6,3,6)));
        return f;
    }

    JLabel label(String text,Font f){
        JLabel l=new JLabel(text); l.setFont(f); return l;
    }

    void addFR(JPanel p,GridBagConstraints g,String l1,Component f1,String l2,Component f2){
        g.gridx=0;g.weightx=0;p.add(label(l1,FB),g);
        g.gridx=1;g.weightx=1;p.add(f1,g);
        g.gridx=2;g.weightx=0;p.add(label(l2,FB),g);
        g.gridx=3;g.weightx=1;p.add(f2,g);
    }

    boolean confirm(String msg){
        return JOptionPane.showConfirmDialog(this,msg,"Confirm",
            JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION;
    }

    void status(String msg){ if(lblStatus!=null) lblStatus.setText("  "+msg); }
    String trunc(String s,int max){return s.length()>max?s.substring(0,max-1)+"…":s;}
    double parseD(String s){try{return Double.parseDouble(s.replace(",",""));}catch(Exception e){return 0;}}

    // ══════════════════════════════════════════════════════════
    //  SEED DATA
    // ══════════════════════════════════════════════════════════
    void seedData(){
        // Categories
        categories.add(new Category("FOOD","Food & Beverages"));
        categories.add(new Category("HH","Household"));
        categories.add(new Category("HLT","Health & Beauty"));
        categories.add(new Category("STAT","Stationery"));
        categories.add(new Category("ELEC","Electronics"));
        categories.add(new Category("CLO","Clothing"));

        // Products — 6-digit shop SKU  +  manufacturer barcode
        products.add(new Product("100001","5010005","Unga Flour 2kg",    "FOOD",120,185,50,"Unga Ltd",10));
        products.add(new Product("100002","8888877","Cooking Oil 1L",    "FOOD",150,220,30,"Bidco",   8));
        products.add(new Product("100003","6009002","Sugar 1kg",         "FOOD", 70, 95,45,"Mumias",  10));
        products.add(new Product("100004","5000112","Milk 500ml",        "FOOD", 40, 60,60,"Brookside",15));
        products.add(new Product("100005","6001007","Tea Leaves 250g",   "FOOD", 55, 80,40,"Ketepa",  10));
        products.add(new Product("100006","6002200","Maize Meal 2kg",    "FOOD", 95,130,35,"Pembe",   10));
        products.add(new Product("100007","9001054","Washing Powder 500g","HH",  75,110,25,"Omo",      5));
        products.add(new Product("100008","9002034","Bar Soap 800g",     "HH",   60, 85,30,"Geisha",   8));
        products.add(new Product("100009","3001090","Toothpaste 100ml",  "HLT",  45, 65,20,"Colgate",  5));
        products.add(new Product("100010","4001120","Exercise Book 200pg","STAT", 25, 40,100,"Panaprint",20));
        products.add(new Product("100011","4002340","Biro Pen Dozen",    "STAT", 40, 60, 50,"Bic",     10));
        products.add(new Product("100012","5500234","Earphones",         "ELEC",200,350, 15,"Generic",  3));
        products.add(new Product("100013","5500890","USB-C Charger",     "ELEC",280,450, 10,"Generic",  3));
        products.add(new Product("100014","3002670","Panadol 24s",       "HLT",  35, 60, 40,"GSK",     10));
        products.add(new Product("100015","6003310","Bread 400g",        "FOOD", 38, 55, 20,"Supa",    10));

        // Seed a couple of customers
        Customer c1=new Customer("C0001","John Mwangi","0712345678");
        c1.points=45; c1.totalSpent=4500; customers.add(c1);
        Customer c2=new Customer("C0002","Grace Wanjiku","0723456789");
        c2.points=120; c2.totalSpent=12000; customers.add(c2);
        custSeq=3;
    }
}