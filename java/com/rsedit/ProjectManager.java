package com.rsedit;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Mengurus folder proyek di penyimpanan internal aplikasi (getFilesDir()/projects). */
final class ProjectManager {
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private final Context ctx;
    final File root;

    ProjectManager(Context ctx) {
        this.ctx = ctx;
        this.root = new File(ctx.getFilesDir(), "projects");
        root.mkdirs();
    }

    static boolean validProjectName(String n) {
        return n != null && n.matches("[A-Za-z0-9_\\-]{1,40}");
    }

    static boolean validFileName(String n) {
        return n != null && n.matches("[A-Za-z0-9_.\\-]{1,60}") && !n.equals(".") && !n.equals("..");
    }

    List<String> listProjects() {
        List<String> out = new ArrayList<String>();
        File[] kids = root.listFiles();
        if (kids != null) {
            for (File f : kids) {
                if (f.isDirectory()) out.add(f.getName());
            }
        }
        Collections.sort(out);
        return out;
    }

    File projectDir(String name) {
        return new File(root, name);
    }

    File createProject(String name) throws IOException {
        if (!validProjectName(name)) {
            throw new IOException("Nama proyek hanya boleh huruf, angka, _ dan -");
        }
        File dir = projectDir(name);
        if (dir.exists()) {
            throw new IOException("Proyek '" + name + "' sudah ada");
        }
        copyAsset("template", dir);
        return dir;
    }

    private void copyAsset(String path, File dest) throws IOException {
        AssetManager am = ctx.getAssets();
        String[] list = am.list(path);
        if (list != null && list.length > 0) {
            dest.mkdirs();
            for (String s : list) {
                copyAsset(path + "/" + s, new File(dest, s));
            }
        } else {
            File parent = dest.getParentFile();
            if (parent != null) parent.mkdirs();
            InputStream in = am.open(path);
            try {
                OutputStream out = new FileOutputStream(dest);
                try {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                } finally {
                    out.close();
                }
            } finally {
                in.close();
            }
        }
    }

    static String readFile(File f) throws IOException {
        InputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), UTF8);
        } finally {
            in.close();
        }
    }

    static void writeFile(File f, String text) throws IOException {
        File parent = f.getParentFile();
        if (parent != null) parent.mkdirs();
        OutputStream out = new FileOutputStream(f);
        try {
            out.write(text.getBytes(UTF8));
        } finally {
            out.close();
        }
    }

    static void deleteRecursive(File f) {
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) {
                for (File k : kids) deleteRecursive(k);
            }
        }
        f.delete();
    }

    /** true kalau child berada di dalam parent (mencegah akses di luar folder proyek). */
    static boolean isInside(File parent, File child) {
        try {
            String p = parent.getCanonicalPath();
            String c = child.getCanonicalPath();
            return c.equals(p) || c.startsWith(p + File.separator);
        } catch (IOException e) {
            return false;
        }
    }
}
