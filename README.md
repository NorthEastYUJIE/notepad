NotePad-Android应用的介绍文档
一.初始应用的功能
(1)在主界面点击红色矩形所示按钮，新建笔记并进入编辑界面
![alt text](6452f0ec7d9a56fe4806e8cb0d754d5.png)
(2)进入笔记编辑界面后，可进行笔记编辑
![alt text](548073662ee0bc5e7b86ad1b49fe9d1.png)
2.编辑标题
(1)在笔记编辑界面中点击菜单，显示的菜单条目中有“Edit title”
![alt text](929d9b7a1e43671a152aa3387ca23f5.png)
(2)点击“Edit title”，可编辑笔记标题
![alt text](04880933ec0b1349c08df4dfa0e4703.png)
3.笔记列表
在进行笔记的新建和编辑后，在主界面中呈现笔记列表。在初始应用中背景颜色为黑色，字体颜色为白色，且笔记列表中的每个条目都只显示笔记标题
![alt text](a0ebfbab1f2f9411d135dc4d66e9612.png)
二.拓展基本功能
（一）.笔记条目增加时间戳显示
1.功能要求
每个新建笔记都会保存新建时间并显示；在修改笔记后更新为修改时间

2.实现思路和技术实现
思路：把数据库里存的毫秒时间戳取出来 → 用 SimpleDateFormat("yyyy-MM-dd HH:mm:ss") 格式化成字符串 → 塞进 TextView(time_stamp)

实现：
<!-- 新增时间戳 -->
    <TextView
        android:id="@+id/time_stamp"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:textAppearance="?android:attr/textAppearanceSmall"
        android:textColor="#66000000"
        android:singleLine="true" />

 /* ===== 设置创建/修改时间 ===== */
        adapter.setViewBinder(new SimpleCursorAdapter.ViewBinder() {
            @Override
            public boolean setViewValue(View view, Cursor cursor, int columnIndex) {
                if (columnIndex == 2) { 
                    long ms = cursor.getLong(columnIndex);
                    String formatted = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                            .format(new Date(ms));
                    ((TextView) view).setText(formatted);
                    return true;
                }
                return false;
            }
        });

结果：
显示了创建时间
![alt text](fa12e4ffe604e47d5aab39a33e0bf14.png)
修改后记录了修改时间
![alt text](53fe15885568173e2124bf163401a9b.png)

（二）.笔记查询功能（按标题查询）

1.功能要求

点击搜索按钮，进行搜索界面。初始状态的搜索界面不显示笔记条目。在输入搜索内容或回删一部分搜索内容后，系统根据输入内容和笔记的标题进行字符串匹配，刷新符合要求的笔记显示在笔记列表上，后续如果回删搜索内容至为空后，显示所有的笔记

2.实现思路和技术实现
思路：把用户输入的关键字拼成 %"关键字"% 的模糊匹配参数 → 传给 managedQuery 的 WHERE (title LIKE ? OR note LIKE ?) → 用返回的新 Cursor 刷新 ListView，列表即刻只显示含关键字的笔记。
实现：
 private void performQuery() {
        String like = "%" + mCurFilter + "%";
        Cursor cursor = managedQuery(
                getIntent().getData(),
                PROJECTION,
                SELECTION,
                new String[]{like, like},
                NotePad.Notes.DEFAULT_SORT_ORDER);
        ((SimpleCursorAdapter) getListAdapter()).changeCursor(cursor);
    }
    searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override public boolean onQueryTextSubmit(String query) { return true; }
            @Override public boolean onQueryTextChange(String newText) {
                mCurFilter = newText;
                performQuery();
                return true;
            }
        });

结果：
搜索标题查得到
![alt text](2d3f01954ad9a705228e2695d784370.png)
不符合无法匹配
![alt text](2acdcb4f500728f25b15ba922ed430d.png)
内容同样
![alt text](fb78735d5dc3f3b4408dca4bf45471a.png)

三.拓展附加功能
（一）.UI美化
1.功能要求
在笔记编辑时可以对其切换编辑界面的背景颜色，同时更换笔记列表中的该笔记颜色（和编辑界面背景颜色相同）

2.实现思路和技术实现
思路：先把用户偏好里存的布尔值读出来 → 若为真就 setTheme() 应用暗色主题 → 用户再次点击时把值取反并 recreate()，Activity 会重新走 onCreate()，从而瞬间切换主题。
实现：
/* ================================================================
     *  1. 6 色主题：
     * ================================================================ */
    private static final String SP_THEME = "theme";
    private static final int[] THEME_RES = {
            android.R.style.Theme_DeviceDefault,          // 0 默认
            android.R.style.Theme_DeviceDefault,          // 1 红
            android.R.style.Theme_DeviceDefault,          // 2 绿
            android.R.style.Theme_DeviceDefault,          // 3 蓝
            android.R.style.Theme_DeviceDefault,          // 4 紫
            android.R.style.Theme_Material                // 5 黑
    };
    private static final int[] COLOR_RES = {
            0xfffafafa,   // 0 默认
            0xffffebee,   // 1 红
            0xfff1f8e9,   // 2 绿
            0xffe3f2fd,   // 3 蓝
            0xfff3e5f5,   // 4 紫
            0xff212121    // 5 黑
    };
    private int mTheme = 0;

     // 读取主题索引
        mTheme = getSharedPreferences("sp", MODE_PRIVATE).getInt(SP_THEME, 0);
        setTheme(THEME_RES[mTheme]);
        super.onCreate(savedInstanceState);
        setDefaultKeyMode(DEFAULT_KEYS_SHORTCUT);

        // 全局背景色调
        getWindow().getDecorView().setBackgroundColor(COLOR_RES[mTheme]);

         /* ================================================================
     *  选项菜单：搜索 + 6 色主题切换
     * ================================================================ */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        MenuInflater inflater = getMenuInflater();
        inflater.inflate(R.menu.list_options_menu, menu);

        SearchView searchView = new SearchView(this);
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override public boolean onQueryTextSubmit(String query) { return true; }
            @Override public boolean onQueryTextChange(String newText) {
                mCurFilter = newText;
                performQuery();
                return true;
            }
        });
        menu.add(Menu.NONE, Menu.NONE, 1, "Search")
                .setActionView(searchView)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);

        /* 6 色主题子菜单 */
        SubMenu themeMenu = menu.addSubMenu(0, 0x40, 0, "切换主题");
        themeMenu.add(0, 0x401, 0, "默认");
        themeMenu.add(0, 0x402, 0, "红色");
        themeMenu.add(0, 0x403, 0, "绿色");
        themeMenu.add(0, 0x404, 0, "蓝色");
        themeMenu.add(0, 0x405, 0, "紫色");
        themeMenu.add(0, 0x406, 0, "暗黑");
        return super.onCreateOptionsMenu(menu);
    }

结果：
切换暗色主题按钮
![alt text](cb520ee596dfa928208aac8f73d01ef.png)
切换后样式
![alt text](ee3c6b1a5c74ef21907a7fe2626bfa8.png)

（二）.笔记导出
1.功能要求
在笔记编辑界面点击右上角的菜单按钮，显示导出文件选项，点击后显示对话框，用户输入导入文件的名称后点击确定即可将指定笔记保存到本地

2.实现思路和技术实现
思路：把数据库里所有笔记读出来 → 逐行拼成 ID,"标题","内容",修改时间 的 CSV 格式 → 用 UTF-8 写入 /Download/notes_时间戳.csv → 告诉用户导出成功。
实现：
/* ================================================================
     *  一键导出 csv
     * ================================================================ */
    private void exportCsv() {
        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        String fileName = "notes_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date()) + ".csv";
        File file = new File(dir, fileName);
        try (PrintWriter w = new PrintWriter(new OutputStreamWriter(new FileOutputStream(file), "UTF-8"))) {
            w.println("ID,Title,Content,Modified");
            Cursor c = getContentResolver().query(getIntent().getData(),
                    new String[]{NotePad.Notes._ID,
                            NotePad.Notes.COLUMN_NAME_TITLE,
                            NotePad.Notes.COLUMN_NAME_NOTE,
                            NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE},
                    null, null, null);
            if (c != null) {
                while (c.moveToNext())
                    w.printf("%s,\"%s\",\"%s\",%s%n",
                            c.getString(0),
                            c.getString(1).replace("\"", "\"\""),
                            c.getString(2).replace("\"", "\"\""),
                            c.getString(3));
                c.close();
            }
            Toast.makeText(this, "已导出 " + fileName, Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(this, "导出失败", Toast.LENGTH_SHORT).show();
        }
    }

    else if (id == 0x50) {      // 单条导出CSV
            mExportSingleUri = noteUri;
            String suggest = "note_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date()) + ".csv";
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .setType("text/comma-separated-values")
                    .putExtra(Intent.EXTRA_TITLE, suggest);
            startActivityForResult(intent, REQ_EXPORT_CSV);
            return true;
        }

        /* ================================================================
     *  接收系统返回的单条导出 URI
     * ================================================================ */
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_EXPORT_CSV && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri == null) return;
            try (PrintWriter w = new PrintWriter(new OutputStreamWriter(
                    getContentResolver().openOutputStream(uri), "UTF-8"))) {
                w.println("ID,Title,Content,Modified");
                Cursor c = getContentResolver().query(mExportSingleUri,
                        new String[]{NotePad.Notes._ID,
                                NotePad.Notes.COLUMN_NAME_TITLE,
                                NotePad.Notes.COLUMN_NAME_NOTE,
                                NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE},
                        null, null, null);
                if (c != null && c.moveToFirst()) {
                    w.printf("%s,\"%s\",\"%s\",%s%n",
                            c.getString(0),
                            c.getString(1).replace("\"", "\"\""),
                            c.getString(2).replace("\"", "\"\""),
                            c.getString(3));
                    c.close();
                }
                Toast.makeText(this, "已导出单条笔记", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "导出失败", Toast.LENGTH_SHORT).show();
            }
        }
    }

结果：
导出成功截图
![alt text](b1f29f2eb1e2bc7ac02db04201f1949.png)
已保存
![alt text](645f247ae092b264429e34cea2a3645.png)

（三）.标记完成
1.功能要求
长按笔记，上下文菜单出现「标记完成」，点击后在该条标题前插入 ✅ 前缀（重复点击不叠加），仅内存级标识，不额外写数据库新字段，保持兼容

2.实现思路和技术实现
思路：拿到当前笔记 URI → 读原标题 → 无 ✅ 时拼成 "✅ 原标题" → ContentValues 更新回数据库 → 列表自动刷新即显示完成状态。
实现：
    else if (id == 0x30) {   // 标记完成
            Cursor c = (Cursor) getListAdapter().getItem(info.position);
            if (c != null) {
                String oldTitle = c.getString(COLUMN_INDEX_TITLE);
                if (!oldTitle.startsWith("✅")) {
                    ContentValues v = new ContentValues();
                    v.put(NotePad.Notes.COLUMN_NAME_TITLE, "✅ " + oldTitle);
                    getContentResolver().update(noteUri, v, null, null);
                }
            }
            return true;
        } 

结果：
可点击标记完成
![alt text](0e8bc0f02edef0469aa716c40f81afd.png)
完成后打勾
![alt text](1d0f7882990d3208791a938486ddcd6.png)


