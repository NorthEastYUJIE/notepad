/*
 * Copyright (C) 2007 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.example.android.notepad;

import android.app.ListActivity;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.ContextMenu;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.SubMenu;
import android.view.View;
import android.view.ContextMenu.ContextMenuInfo;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.SimpleCursorAdapter;
import android.widget.SearchView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Displays a list of notes. Will display notes from the {@link Uri}
 * provided in the incoming Intent if there is one, otherwise defaults to the
 * {@link NotePadProvider}.
 *
 * NOTE: Provider operations run on UI thread here for readability only.
 */
public class NotesList extends ListActivity {

    private static final String TAG = "NotesList";

    private static final String[] PROJECTION = new String[] {
            NotePad.Notes._ID,
            NotePad.Notes.COLUMN_NAME_TITLE,
            NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE
    };

    private static final int COLUMN_INDEX_TITLE = 1;

    private String mCurFilter = "";
    private static final String SELECTION = "(" +
            NotePad.Notes.COLUMN_NAME_TITLE + " LIKE ?) OR (" +
            NotePad.Notes.COLUMN_NAME_NOTE + " LIKE ?)";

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

    /* ================================================================
     *  2. 单条导出 CSV：
     * ================================================================ */
    private static final int REQ_EXPORT_CSV = 100;
    private Uri mExportSingleUri;

    /* ================================================================
     *  暗色主题预加载 + 全局背景色调
     * ================================================================ */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // 读取主题索引
        mTheme = getSharedPreferences("sp", MODE_PRIVATE).getInt(SP_THEME, 0);
        setTheme(THEME_RES[mTheme]);
        super.onCreate(savedInstanceState);
        setDefaultKeyMode(DEFAULT_KEYS_SHORTCUT);

        // 全局背景色调
        getWindow().getDecorView().setBackgroundColor(COLOR_RES[mTheme]);

        Intent intent = getIntent();
        if (intent.getData() == null) {
            intent.setData(NotePad.Notes.CONTENT_URI);
        }
        getListView().setOnCreateContextMenuListener(this);

        Cursor cursor = managedQuery(
                getIntent().getData(),
                PROJECTION,
                null,
                null,
                NotePad.Notes.DEFAULT_SORT_ORDER);

        String[] dataColumns = {
                NotePad.Notes.COLUMN_NAME_TITLE,
                NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE
        };
        int[] viewIDs = {
                android.R.id.text1,
                R.id.time_stamp
        };

        SimpleCursorAdapter adapter = new SimpleCursorAdapter(
                this,
                R.layout.noteslist_item,
                cursor,
                dataColumns,
                viewIDs);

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

        setListAdapter(adapter);
    }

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

    /* ================================================================
     *  长按上下文菜单：系统原有项 + ✅标记完成 + 单条导出CSV
     * ================================================================ */
    @Override
    public void onCreateContextMenu(ContextMenu menu, View view, ContextMenuInfo menuInfo) {
        AdapterView.AdapterContextMenuInfo info;
        try {
            info = (AdapterView.AdapterContextMenuInfo) menuInfo;
        } catch (ClassCastException e) {
            Log.e(TAG, "bad menuInfo", e);
            return;
        }
        Cursor cursor = (Cursor) getListAdapter().getItem(info.position);
        if (cursor == null) return;
        MenuInflater inflater = getMenuInflater();
        inflater.inflate(R.menu.list_context_menu, menu);
        menu.setHeaderTitle(cursor.getString(COLUMN_INDEX_TITLE));
        Intent intent = new Intent(null, Uri.withAppendedPath(getIntent().getData(),
                Integer.toString((int) info.id)));
        intent.addCategory(Intent.CATEGORY_ALTERNATIVE);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        menu.addIntentOptions(Menu.CATEGORY_ALTERNATIVE, 0, 0,
                new ComponentName(this, NotesList.class), null, intent, 0, null);

        menu.add(0, 0x30, 0, "标记完成");
        menu.add(0, 0x50, 0, "导出CSV");
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        AdapterView.AdapterContextMenuInfo info;
        try {
            info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        } catch (ClassCastException e) {
            Log.e(TAG, "bad menuInfo", e);
            return false;
        }
        Uri noteUri = ContentUris.withAppendedId(getIntent().getData(), info.id);
        int id = item.getItemId();
        if (id == R.id.context_open) {
            startActivity(new Intent(Intent.ACTION_EDIT, noteUri));
            return true;
        } else if (id == R.id.context_copy) {
            ClipboardManager clipboard = (ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newUri(getContentResolver(), "Note", noteUri));
            return true;
        } else if (id == R.id.context_delete) {
            getContentResolver().delete(noteUri, null, null);
            return true;
        } else if (id == 0x30) {   // 标记完成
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
        } else if (id == 0x50) {      // 单条导出CSV
            mExportSingleUri = noteUri;
            String suggest = "note_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date()) + ".csv";
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .setType("text/comma-separated-values")
                    .putExtra(Intent.EXTRA_TITLE, suggest);
            startActivityForResult(intent, REQ_EXPORT_CSV);
            return true;
        }
        return super.onContextItemSelected(item);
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

    /* ================================================================
     *  选项菜单追加主题切换
     * ================================================================ */
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.menu_add) {
            startActivity(new Intent(Intent.ACTION_INSERT, getIntent().getData()));
            return true;
        } else if (item.getItemId() == R.id.menu_paste) {
            startActivity(new Intent(Intent.ACTION_PASTE, getIntent().getData()));
            return true;
        } else if (item.getItemId() == 0x10) {      // 原有：全部导出
            exportCsv();
            return true;
        } else if (item.getItemId() == 0x20) {      // 原有：切换暗色
            boolean dark = getSharedPreferences("sp", MODE_PRIVATE).getBoolean("dark", false);
            getSharedPreferences("sp", MODE_PRIVATE).edit().putBoolean("dark", !dark).apply();
            recreate();
            return true;
        } else if (item.getItemId() >= 0x401 && item.getItemId() <= 0x406) { // 6 色主题
            int idx = item.getItemId() - 0x401;
            getSharedPreferences("sp", MODE_PRIVATE).edit().putInt(SP_THEME, idx).apply();
            recreate();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        super.onPrepareOptionsMenu(menu);
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        MenuItem mPasteItem = menu.findItem(R.id.menu_paste);
        if (clipboard.hasPrimaryClip()) {
            mPasteItem.setEnabled(true);
        } else {
            mPasteItem.setEnabled(false);
        }
        final boolean haveItems = getListAdapter().getCount() > 0;
        if (haveItems) {
            Uri uri = ContentUris.withAppendedId(getIntent().getData(), getSelectedItemId());
            Intent[] specifics = new Intent[1];
            specifics[0] = new Intent(Intent.ACTION_EDIT, uri);
            MenuItem[] items = new MenuItem[1];
            Intent intent = new Intent(null, uri);
            intent.addCategory(Intent.CATEGORY_ALTERNATIVE);
            menu.addIntentOptions(Menu.CATEGORY_ALTERNATIVE, Menu.NONE, Menu.NONE,
                    null, specifics, intent, Menu.NONE, items);
            if (items[0] != null) {
                items[0].setShortcut('1', 'e');
            }
        } else {
            menu.removeGroup(Menu.CATEGORY_ALTERNATIVE);
        }
        return true;
    }

    @Override
    protected void onListItemClick(ListView l, View v, int position, long id) {
        Uri uri = ContentUris.withAppendedId(getIntent().getData(), id);
        String action = getIntent().getAction();
        if (Intent.ACTION_PICK.equals(action) || Intent.ACTION_GET_CONTENT.equals(action)) {
            setResult(RESULT_OK, new Intent().setData(uri));
        } else {
            startActivity(new Intent(Intent.ACTION_EDIT, uri));
        }
    }
}