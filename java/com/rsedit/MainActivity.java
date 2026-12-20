package com.rsedit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** IDE: editor kode, file tree, manajemen proyek, panel log, tombol viewport 3D. */
public class MainActivity extends Activity {

    private static final int BG = 0xFF14161B;
    private static final int PANEL = 0xFF1C1F26;
    private static final int TEXT = 0xFFD7DAE0;
    private static final int ACCENT = 0xFFE8A34A;
    private static final int DIM = 0xFF7B8190;
    private static final long MAX_FILE_BYTES = 1024 * 1024;
    private static final int MAX_LOG_CHARS = 20000;

    private interface Callback {
        void ok(String value);
    }

    private static final class Entry {
        File file;
        int depth;
        boolean dir;
    }

    private ProjectManager pm;
    private File projectDir;
    private File currentFile;
    private boolean dirty;
    private boolean loading;

    private final Set<String> expanded = new HashSet<String>();
    private final List<Entry> entries = new ArrayList<Entry>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private TextView titleView;
    private EditText editor;
    private ListView tree;
    private TreeAdapter treeAdapter;
    private ScrollView logScroll;
    private TextView logView;

    private final Runnable highlightTask = new Runnable() {
        @Override
        public void run() {
            if (currentFile != null && currentFile.getName().endsWith(".rs")) {
                Highlighter.apply(editor.getText());
            }
        }
    };

    // ------------------------------------------------------------------ siklus hidup

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        pm = new ProjectManager(this);
        buildUi();
        log("Rust Engine IDE siap.");
        bootProject();
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveCurrent(false);
    }

    @Override
    public void onBackPressed() {
        if (tree.getVisibility() == View.VISIBLE) {
            tree.setVisibility(View.GONE);
        } else {
            super.onBackPressed();
        }
    }

    // ------------------------------------------------------------------ UI

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private Button button(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(TEXT);
        b.setBackgroundColor(PANEL);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        b.setLayoutParams(lp);
        return b;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);

        // --- toolbar
        HorizontalScrollView toolScroll = new HorizontalScrollView(this);
        toolScroll.setHorizontalScrollBarEnabled(false);
        toolScroll.setBackgroundColor(BG);
        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setPadding(dp(4), dp(2), dp(4), dp(2));
        tools.addView(button("Files", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleTree();
            }
        }));
        tools.addView(button("Proyek", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showProjectMenu();
            }
        }));
        tools.addView(button("Simpan", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveCurrent(true);
            }
        }));
        tools.addView(button("Viewport 3D", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openViewport();
            }
        }));
        tools.addView(button("Build", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBuild();
            }
        }));
        tools.addView(button("+File", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                newEntry(targetDir(), false);
            }
        }));
        tools.addView(button("+Folder", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                newEntry(targetDir(), true);
            }
        }));
        tools.addView(button("Log", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleLog();
            }
        }));
        toolScroll.addView(tools);
        root.addView(toolScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- judul file aktif
        titleView = new TextView(this);
        titleView.setTextColor(DIM);
        titleView.setTextSize(12);
        titleView.setSingleLine(true);
        titleView.setPadding(dp(10), dp(2), dp(10), dp(4));
        root.addView(titleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- area tengah: editor + file tree (overlay)
        FrameLayout area = new FrameLayout(this);

        editor = new EditText(this);
        editor.setBackgroundColor(BG);
        editor.setTextColor(TEXT);
        editor.setHintTextColor(DIM);
        editor.setHint("Buka file lewat tombol Files");
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setTextSize(13);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setHorizontallyScrolling(true);
        editor.setPadding(dp(10), dp(6), dp(10), dp(6));
        editor.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        editor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (loading) return;
                if (!dirty) {
                    dirty = true;
                    updateTitle();
                }
                handler.removeCallbacks(highlightTask);
                handler.postDelayed(highlightTask, 250);
            }
        });
        area.addView(editor, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tree = new ListView(this);
        tree.setBackgroundColor(PANEL);
        tree.setDividerHeight(0);
        treeAdapter = new TreeAdapter();
        tree.setAdapter(treeAdapter);
        tree.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                onTreeClick(entries.get(pos));
            }
        });
        tree.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                showEntryMenu(entries.get(pos));
                return true;
            }
        });
        tree.setVisibility(View.GONE);
        area.addView(tree, new FrameLayout.LayoutParams(dp(280), ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.START));

        root.addView(area, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // --- tombol simbol cepat untuk ngoding di HP
        HorizontalScrollView keyScroll = new HorizontalScrollView(this);
        keyScroll.setHorizontalScrollBarEnabled(false);
        keyScroll.setBackgroundColor(PANEL);
        LinearLayout keys = new LinearLayout(this);
        keys.setOrientation(LinearLayout.HORIZONTAL);
        String[] symbols = {"Tab", "{", "}", "(", ")", "[", "]", ";", ":", "::", "->", "=>", "\"", "'",
                "<", ">", "=", "&", "|", "!", "#", "_", ".", ",", "//"};
        for (final String s : symbols) {
            Button k = button(s, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    insertText(s.equals("Tab") ? "    " : s);
                }
            });
            k.setFocusable(false);
            k.setFocusableInTouchMode(false);
            keys.addView(k);
        }
        keyScroll.addView(keys);
        root.addView(keyScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- panel log
        logScroll = new ScrollView(this);
        logScroll.setBackgroundColor(0xFF0E1014);
        logView = new TextView(this);
        logView.setTextColor(0xFFB8BDC9);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextSize(11);
        logView.setPadding(dp(8), dp(4), dp(8), dp(4));
        logScroll.addView(logView);
        root.addView(logScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(110)));

        setContentView(root);
    }

    private void toggleTree() {
        tree.setVisibility(tree.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
    }

    private void toggleLog() {
        logScroll.setVisibility(logScroll.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
    }

    private void updateTitle() {
        String name = projectDir == null ? "(belum ada proyek)" : projectDir.getName();
        if (currentFile != null && projectDir != null) {
            String rel = currentFile.getAbsolutePath().substring(projectDir.getAbsolutePath().length());
            name = name + rel + (dirty ? "  *" : "");
        }
        titleView.setText(name);
    }

    // ------------------------------------------------------------------ log

    private void log(String msg) {
        String line = clock.format(new Date()) + "  " + msg + "\n";
        CharSequence old = logView.getText();
        String all = old.toString() + line;
        if (all.length() > MAX_LOG_CHARS) {
            all = all.substring(all.length() - MAX_LOG_CHARS);
        }
        logView.setText(all);
        logScroll.post(new Runnable() {
            @Override
            public void run() {
                logScroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    // ------------------------------------------------------------------ proyek

    private void bootProject() {
        SharedPreferences sp = getSharedPreferences("ide", MODE_PRIVATE);
        String last = sp.getString("last", null);
        List<String> all = pm.listProjects();
        if (last == null || !all.contains(last)) {
            if (all.isEmpty()) {
                try {
                    pm.createProject("demo");
                    last = "demo";
                    log("Proyek 'demo' dibuat dari template.");
                } catch (IOException e) {
                    log("GAGAL membuat proyek: " + e.getMessage());
                    updateTitle();
                    return;
                }
            } else {
                last = all.get(0);
            }
        }
        openProject(last);
        File lib = new File(projectDir, "src/lib.rs");
        if (lib.isFile()) openFile(lib);
    }

    private void openProject(String name) {
        saveCurrent(false);
        projectDir = pm.projectDir(name);
        expanded.clear();
        expanded.add(new File(projectDir, "src").getAbsolutePath());
        currentFile = null;
        dirty = false;
        setEditorText("");
        getSharedPreferences("ide", MODE_PRIVATE).edit().putString("last", name).apply();
        rebuildTree();
        updateTitle();
        log("Proyek dibuka: " + name);
    }

    private void showProjectMenu() {
        final List<String> all = pm.listProjects();
        final List<String> items = new ArrayList<String>(all);
        items.add("+ Proyek baru...");
        new AlertDialog.Builder(this)
                .setTitle("Proyek")
                .setItems(items.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == all.size()) {
                            prompt("Nama proyek baru", "contoh: game1", "", new Callback() {
                                @Override
                                public void ok(String v) {
                                    try {
                                        pm.createProject(v);
                                        openProject(v);
                                        File lib = new File(projectDir, "src/lib.rs");
                                        if (lib.isFile()) openFile(lib);
                                    } catch (IOException e) {
                                        log("GAGAL: " + e.getMessage());
                                    }
                                }
                            });
                        } else {
                            openProject(all.get(which));
                        }
                    }
                })
                .show();
    }

    // ------------------------------------------------------------------ file tree

    private void rebuildTree() {
        entries.clear();
        if (projectDir != null) addChildren(projectDir, 0);
        treeAdapter.notifyDataSetChanged();
    }

    private void addChildren(File dir, int depth) {
        File[] kids = dir.listFiles();
        if (kids == null) return;
        List<File> sorted = new ArrayList<File>();
        for (File f : kids) {
            String n = f.getName();
            if (n.startsWith(".") || (depth == 0 && (n.equals("target") || n.equals("build")))) continue;
            sorted.add(f);
        }
        Collections.sort(sorted, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        for (File f : sorted) {
            Entry e = new Entry();
            e.file = f;
            e.depth = depth;
            e.dir = f.isDirectory();
            entries.add(e);
            if (e.dir && expanded.contains(f.getAbsolutePath())) {
                addChildren(f, depth + 1);
            }
        }
    }

    private final class TreeAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return entries.size();
        }

        @Override
        public Object getItem(int i) {
            return entries.get(i);
        }

        @Override
        public long getItemId(int i) {
            return i;
        }

        @Override
        public View getView(int i, View convert, ViewGroup parent) {
            TextView t = convert instanceof TextView ? (TextView) convert : new TextView(MainActivity.this);
            Entry e = entries.get(i);
            boolean open = e.dir && expanded.contains(e.file.getAbsolutePath());
            String mark = e.dir ? (open ? "v " : "> ") : "   ";
            t.setText(mark + e.file.getName());
            t.setTextSize(14);
            t.setSingleLine(true);
            t.setPadding(dp(10 + e.depth * 16), dp(10), dp(8), dp(10));
            boolean isCurrent = currentFile != null && e.file.equals(currentFile);
            t.setTextColor(e.dir ? ACCENT : TEXT);
            t.setBackgroundColor(isCurrent ? 0xFF2A2F3A : PANEL);
            return t;
        }
    }

    private void onTreeClick(Entry e) {
        if (e.dir) {
            String p = e.file.getAbsolutePath();
            if (!expanded.remove(p)) expanded.add(p);
            rebuildTree();
        } else {
            openFile(e.file);
            tree.setVisibility(View.GONE);
        }
    }

    private void showEntryMenu(final Entry e) {
        final File base = e.dir ? e.file : e.file.getParentFile();
        String[] items = {"File baru di sini", "Folder baru di sini", "Ganti nama", "Hapus"};
        new AlertDialog.Builder(this)
                .setTitle(e.file.getName())
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) newEntry(base, false);
                        else if (which == 1) newEntry(base, true);
                        else if (which == 2) renameEntry(e.file);
                        else deleteEntry(e.file);
                    }
                })
                .show();
    }

    /** Folder tujuan untuk +File / +Folder: folder file yang sedang dibuka, atau akar proyek. */
    private File targetDir() {
        if (currentFile != null && currentFile.getParentFile() != null) {
            return currentFile.getParentFile();
        }
        return projectDir;
    }

    private void newEntry(final File dir, final boolean folder) {
        if (projectDir == null || dir == null) {
            log("Belum ada proyek.");
            return;
        }
        prompt(folder ? "Nama folder baru" : "Nama file baru", folder ? "assets" : "util.rs", "",
                new Callback() {
                    @Override
                    public void ok(String name) {
                        if (!ProjectManager.validFileName(name)) {
                            log("Nama tidak valid (huruf, angka, . _ - saja).");
                            return;
                        }
                        File f = new File(dir, name);
                        if (f.exists()) {
                            log("Sudah ada: " + name);
                            return;
                        }
                        try {
                            if (folder) {
                                if (!f.mkdirs()) throw new IOException("mkdir gagal");
                            } else {
                                ProjectManager.writeFile(f, "");
                            }
                            expanded.add(dir.getAbsolutePath());
                            rebuildTree();
                            log("Dibuat: " + name);
                            if (!folder) openFile(f);
                        } catch (IOException e) {
                            log("GAGAL: " + e.getMessage());
                        }
                    }
                });
    }

    private void renameEntry(final File f) {
        prompt("Ganti nama", f.getName(), f.getName(), new Callback() {
            @Override
            public void ok(String name) {
                if (!ProjectManager.validFileName(name)) {
                    log("Nama tidak valid.");
                    return;
                }
                File to = new File(f.getParentFile(), name);
                if (to.exists()) {
                    log("Sudah ada: " + name);
                    return;
                }
                boolean wasCurrent = f.equals(currentFile);
                if (wasCurrent) saveCurrent(false);
                if (f.renameTo(to)) {
                    if (wasCurrent) currentFile = to;
                    rebuildTree();
                    updateTitle();
                    log("Diganti nama menjadi " + name);
                } else {
                    log("GAGAL mengganti nama.");
                }
            }
        });
    }

    private void deleteEntry(final File f) {
        new AlertDialog.Builder(this)
                .setTitle("Hapus '" + f.getName() + "'?")
                .setMessage(f.isDirectory() ? "Folder dan isinya akan dihapus permanen." : "File akan dihapus permanen.")
                .setPositiveButton("Hapus", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        if (currentFile != null && ProjectManager.isInside(f, currentFile)) {
                            currentFile = null;
                            dirty = false;
                            setEditorText("");
                        }
                        ProjectManager.deleteRecursive(f);
                        rebuildTree();
                        updateTitle();
                        log("Dihapus: " + f.getName());
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ------------------------------------------------------------------ editor

    private void setEditorText(String text) {
        loading = true;
        try {
            editor.setText(text);
            editor.setSelection(0);
        } finally {
            loading = false;
        }
        handler.removeCallbacks(highlightTask);
        if (currentFile != null && currentFile.getName().endsWith(".rs")) {
            Highlighter.apply(editor.getText());
        }
    }

    private void openFile(File f) {
        if (f.length() > MAX_FILE_BYTES) {
            log("File terlalu besar untuk editor (maks 1 MB): " + f.getName());
            return;
        }
        saveCurrent(false);
        try {
            String text = ProjectManager.readFile(f);
            currentFile = f;
            dirty = false;
            setEditorText(text);
            updateTitle();
            treeAdapter.notifyDataSetChanged();
        } catch (IOException e) {
            log("GAGAL membuka " + f.getName() + ": " + e.getMessage());
        }
    }

    private void saveCurrent(boolean announce) {
        if (currentFile == null) {
            if (announce) log("Tidak ada file yang dibuka.");
            return;
        }
        if (!dirty) {
            if (announce) log("Tidak ada perubahan.");
            return;
        }
        try {
            ProjectManager.writeFile(currentFile, editor.getText().toString());
            dirty = false;
            updateTitle();
            if (announce) log("Tersimpan: " + currentFile.getName());
        } catch (IOException e) {
            log("GAGAL menyimpan: " + e.getMessage());
        }
    }

    private void insertText(String s) {
        int a = Math.max(0, editor.getSelectionStart());
        int b = Math.max(0, editor.getSelectionEnd());
        int lo = Math.min(a, b);
        int hi = Math.max(a, b);
        editor.getText().replace(lo, hi, s, 0, s.length());
        editor.setSelection(lo + s.length());
    }

    // ------------------------------------------------------------------ aksi

    private void openViewport() {
        saveCurrent(false);
        log("Membuka viewport 3D (proses terpisah)...");
        try {
            startActivity(new Intent(this, ViewportActivity.class));
        } catch (Exception e) {
            log("GAGAL membuka viewport: " + e);
        }
    }

    private void onBuild() {
        saveCurrent(false);
        log("Build di HP belum tersedia. Ini dikerjakan di tahap 3 (toolchain terbundel).");
    }

    private void prompt(String title, String hint, String initial, final Callback cb) {
        final EditText in = new EditText(this);
        in.setSingleLine(true);
        in.setHint(hint);
        in.setText(initial);
        in.setSelection(initial.length());
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(in)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        cb.ok(in.getText().toString().trim());
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
