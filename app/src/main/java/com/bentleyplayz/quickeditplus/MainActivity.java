package com.bentleyplayz.quickeditplus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class MainActivity extends Activity {
  static final int OPEN = 10, CREATE = 11, REEDIT = 12, OPEN_TREE = 13;
  static final String EXTERNAL_STORAGE_DOC_AUTHORITY = "com.android.externalstorage.documents";
  static final String ANDROID_DATA_DOC_ID = "primary:Android/data";
  static final String PREFS_NAME = "quickedit_plus_prefs";
  static final String PREF_LAST_TREE_URI = "last_tree_uri";

  EditText editor;
  TextView name, status;
  Uri uri;
  String filename = "Untitled.txt";
  boolean dirty = false, writeGranted = false;
  String incomingAction = "none";
  int incomingFlags = 0;

  int dp(int n) {
    return (int) (n * getResources().getDisplayMetrics().density + .5f);
  }

  Button btn(String s) {
    Button b = new Button(this);
    b.setText(s);
    b.setAllCaps(false);
    b.setTextSize(12);
    return b;
  }

  public void onCreate(Bundle b) {
    super.onCreate(b);
    ui();
    handle(getIntent());
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    handle(i);
  }

  void ui() {
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(1);
    final int padL = dp(14), padT = dp(12), padR = dp(14), padB = dp(8);
    root.setPadding(padL, padT, padR, padB);
    root.setBackgroundColor(0xfff3f6fb);
    if (Build.VERSION.SDK_INT >= 30) {
      getWindow().setDecorFitsSystemWindows(false);
    }
    root.setOnApplyWindowInsetsListener((v, insets) -> {
      int left = padL, top = padT, right = padR, bottom = padB;
      if (Build.VERSION.SDK_INT >= 30) {
        android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
        android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
        left += bars.left;
        top += bars.top;
        right += bars.right;
        bottom += Math.max(bars.bottom, ime.bottom);
      } else {
        left += insets.getSystemWindowInsetLeft();
        top += insets.getSystemWindowInsetTop();
        right += insets.getSystemWindowInsetRight();
        bottom += insets.getSystemWindowInsetBottom();
      }
      v.setPadding(left, top, right, bottom);
      return Build.VERSION.SDK_INT >= 30 ? WindowInsets.CONSUMED : insets;
    });
    root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
      public void onViewAttachedToWindow(View v) {
        v.requestApplyInsets();
      }

      public void onViewDetachedFromWindow(View v) {
      }
    });

    LinearLayout bar = new LinearLayout(this);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    TextView title = new TextView(this);
    title.setText("QuickEdit Plus");
    title.setTextSize(20);
    title.setTextColor(0xff14243a);
    title.setTypeface(null, 1);
    bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
    Button f = btn("Folder");
    f.setOnClickListener(v -> openFolder());
    bar.addView(f);
    Button o = btn("Open");
    o.setOnClickListener(v -> open());
    bar.addView(o);
    Button n = btn("New");
    n.setOnClickListener(v -> newDoc());
    bar.addView(n);
    root.addView(bar);

    name = new TextView(this);
    name.setText(filename);
    name.setTextColor(0xff526176);
    name.setPadding(0, dp(12), 0, dp(8));
    root.addView(name);

    editor = new EditText(this);
    editor.setGravity(Gravity.TOP | Gravity.START);
    editor.setTypeface(Typeface.MONOSPACE);
    editor.setTextSize(14);
    editor.setPadding(dp(12), dp(12), dp(12), dp(12));
    editor.setBackgroundColor(-1);
    editor.setHint("Start typing or open a file");
    editor.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    root.addView(editor, new LinearLayout.LayoutParams(-1, 0, 1));
    editor.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int a, int c, int f) {
      }

      public void onTextChanged(CharSequence s, int a, int before, int count) {
        dirty = true;
        setStatus("Unsaved changes");
      }

      public void afterTextChanged(Editable e) {
      }
    });

    HorizontalScrollView scroll = new HorizontalScrollView(this);
    LinearLayout actions = new LinearLayout(this);
    Button check = btn("Format / Check JSON");
    check.setOnClickListener(v -> checkJson());
    actions.addView(check, new LinearLayout.LayoutParams(0, dp(48), 1));

    Button save = btn("Save");
    save.setOnClickListener(v -> save());
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
    p.leftMargin = dp(6);
    actions.addView(save, p);

    Button saveAs = btn("Save As");
    saveAs.setOnClickListener(v -> saveAs());
    LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, dp(48), 1);
    p2.leftMargin = dp(6);
    actions.addView(saveAs, p2);

    Button reEdit = btn("Re-Edit");
    reEdit.setOnClickListener(v -> launchReEdit());
    LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(0, dp(48), 1);
    p3.leftMargin = dp(6);
    actions.addView(reEdit, p3);

    scroll.addView(actions);
    root.addView(scroll);

    status = new TextView(this);
    status.setText("Ready");
    status.setTextColor(0xff64748b);
    status.setPadding(0, dp(8), 0, 0);
    root.addView(status);
    setContentView(root);
  }

  void setStatus(String s) {
    status.setText(s);
  }

  void newDoc() {
    uri = null;
    filename = "Untitled.txt";
    editor.setText("");
    dirty = false;
    name.setText(filename);
    setStatus("New document");
  }

  Uri getSavedTreeUri() {
    SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    String saved = prefs.getString(PREF_LAST_TREE_URI, null);
    if (saved != null) {
      Uri parsed = Uri.parse(saved);
      if (hasPersistedTreePermission(parsed)) return parsed;
    }
    try {
      for (UriPermission p : getContentResolver().getPersistedUriPermissions()) {
        if (DocumentsContract.isTreeUri(p.getUri()) && (p.isReadPermission() || p.isWritePermission())) {
          return p.getUri();
        }
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  boolean hasPersistedTreePermission(Uri treeUri) {
    if (treeUri == null) return false;
    try {
      for (UriPermission p : getContentResolver().getPersistedUriPermissions()) {
        if (treeUri.equals(p.getUri()) && (p.isReadPermission() || p.isWritePermission())) {
          return true;
        }
      }
    } catch (Exception ignored) {
    }
    return false;
  }

  void saveTreeUri(Uri treeUri) {
    if (treeUri == null) return;
    getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        .edit()
        .putString(PREF_LAST_TREE_URI, treeUri.toString())
        .apply();
  }

  Uri androidDataTreeInitialUri() {
    return DocumentsContract.buildTreeDocumentUri(EXTERNAL_STORAGE_DOC_AUTHORITY, ANDROID_DATA_DOC_ID);
  }

  Uri androidDataDocumentInitialUri() {
    Uri tree = getSavedTreeUri();
    if (tree != null) {
      String treeDocId = DocumentsContract.getTreeDocumentId(tree);
      return DocumentsContract.buildDocumentUriUsingTree(tree, treeDocId);
    }
    if (uri != null) return uri;
    return DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_DOC_AUTHORITY, ANDROID_DATA_DOC_ID);
  }

  Intent withWriteFlags(Intent intent, Uri targetUri) {
    int flags =
        Intent.FLAG_GRANT_READ_URI_PERMISSION
            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION;
    intent.addFlags(flags);
    intent.putExtra("android.content.extra.SHOW_ADVANCED", true);
    if (targetUri != null && Build.VERSION.SDK_INT >= 26) {
      intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, targetUri);
    }
    return intent;
  }

  void openFolder() {
    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
    withWriteFlags(i, androidDataTreeInitialUri());
    try {
      startActivityForResult(i, OPEN_TREE);
    } catch (ActivityNotFoundException e) {
      setStatus("Folder picker unavailable on this device");
    }
  }

  void open() {
    Uri tree = getSavedTreeUri();
    if (tree != null) {
      showTreeBrowser(tree, DocumentsContract.getTreeDocumentId(tree));
      return;
    }
    launchOpen(OPEN);
  }

  void launchOpen(int request) {
    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    i.addCategory(Intent.CATEGORY_OPENABLE);
    i.setType("*/*");
    withWriteFlags(i, androidDataDocumentInitialUri());
    startActivityForResult(i, request);
  }

  void showTreeBrowser(Uri treeUri, String currentDocId) {
    Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDocId);
    List<String> labels = new ArrayList<>();
    List<String> docIds = new ArrayList<>();
    List<Boolean> isDirs = new ArrayList<>();

    String treeRootId = DocumentsContract.getTreeDocumentId(treeUri);
    if (!treeRootId.equals(currentDocId)) {
      int slash = currentDocId.lastIndexOf('/');
      String parentId = slash > 0 ? currentDocId.substring(0, slash) : treeRootId;
      if (!parentId.startsWith(treeRootId)) parentId = treeRootId;
      labels.add(".. (Parent folder)");
      docIds.add(parentId);
      isDirs.add(true);
    }

    String[] projection = new String[] {
      DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,
      DocumentsContract.Document.COLUMN_MIME_TYPE
    };

    try (Cursor c = getContentResolver().query(childrenUri, projection, null, null, null)) {
      if (c != null) {
        while (c.moveToNext()) {
          String id = c.getString(0);
          String disp = c.getString(1);
          String m = c.getString(2);
          boolean dir = DocumentsContract.Document.MIME_TYPE_DIR.equals(m);
          labels.add((dir ? "[DIR] " : "") + disp);
          docIds.add(id);
          isDirs.add(dir);
        }
      }
    } catch (Exception e) {
      Log.w("QuickEditPlus", "Tree query failed; falling back to system picker", e);
      launchOpen(OPEN);
      return;
    }

    AlertDialog.Builder b = new AlertDialog.Builder(this);
    b.setTitle(currentDocId);
    if (labels.isEmpty()) {
      b.setMessage("Folder is empty.");
    } else {
      b.setItems(labels.toArray(new String[0]), (dialog, which) -> {
        String pickedId = docIds.get(which);
        if (isDirs.get(which)) {
          showTreeBrowser(treeUri, pickedId);
        } else {
          Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, pickedId);
          read(docUri);
        }
      });
    }
    b.setNeutralButton("Change Folder", (d, w) -> openFolder());
    b.setNegativeButton("System Picker", (d, w) -> launchOpen(OPEN));
    b.setPositiveButton("Close", null);
    b.show();
  }

  void launchReEdit() {
    if (uri == null) {
      open();
      return;
    }
    Intent editIntent = new Intent(Intent.ACTION_EDIT);
    editIntent.setDataAndType(uri, mime());
    withWriteFlags(editIntent, uri);
    try {
      startActivityForResult(Intent.createChooser(editIntent, "Edit document"), REEDIT);
    } catch (ActivityNotFoundException ex) {
      Intent viewIntent = new Intent(Intent.ACTION_VIEW);
      viewIntent.setDataAndType(uri, mime());
      withWriteFlags(viewIntent, uri);
      try {
        startActivityForResult(Intent.createChooser(viewIntent, "Open document"), REEDIT);
      } catch (ActivityNotFoundException ignored) {
        setStatus("No edit/view handler available | " + permissionSummary(uri));
      }
    }
  }

  boolean hasReadAccess(Uri u) {
    return u != null
        && (checkUriPermission(
                u,
                android.os.Process.myPid(),
                android.os.Process.myUid(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION)
            == android.content.pm.PackageManager.PERMISSION_GRANTED
            || hasPersistedPermission(u, true));
  }

  boolean hasTempWriteAccess(Uri u) {
    return u != null
        && checkUriPermission(
                u,
                android.os.Process.myPid(),
                android.os.Process.myUid(),
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            == android.content.pm.PackageManager.PERMISSION_GRANTED;
  }

  boolean hasWriteAccess(Uri u) {
    return hasTempWriteAccess(u) || hasPersistedWrite(u);
  }

  boolean hasPersistedPermission(Uri u, boolean readOnly) {
    if (u == null) return false;
    try {
      for (UriPermission p : getContentResolver().getPersistedUriPermissions()) {
        if (u.equals(p.getUri())) {
          if (readOnly && (p.isReadPermission() || p.isWritePermission())) return true;
          if (!readOnly && p.isWritePermission()) return true;
        }
        if (DocumentsContract.isTreeUri(p.getUri()) && u.toString().startsWith(p.getUri().toString())) {
          if (readOnly && (p.isReadPermission() || p.isWritePermission())) return true;
          if (!readOnly && p.isWritePermission()) return true;
        }
      }
    } catch (Exception ignored) {
    }
    return false;
  }

  String permissionSummary(Uri u) {
    return "action="
        + incomingAction
        + ", flags=0x"
        + Integer.toHexString(incomingFlags)
        + ", read="
        + hasReadAccess(u)
        + ", tempWrite="
        + hasTempWriteAccess(u)
        + ", persistedWrite="
        + hasPersistedWrite(u);
  }

  String mime() {
    String s = filename.toLowerCase();
    if (s.endsWith(".json")) return "application/json";
    if (s.endsWith(".xml")) return "application/xml";
    if (s.endsWith(".html")) return "text/html";
    if (s.endsWith(".css")) return "text/css";
    if (s.endsWith(".js")) return "text/javascript";
    if (s.endsWith(".md")) return "text/markdown";
    return "text/plain";
  }

  void save() {
    if (uri == null) {
      saveAs();
      return;
    }
    if (!hasWriteAccess(uri)) {
      Log.w("QuickEditPlus", "Attempting direct write without write grant; " + permissionSummary(uri));
    }
    write(uri);
  }

  void saveAs() {
    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
    i.addCategory(Intent.CATEGORY_OPENABLE);
    i.setType(mime());
    withWriteFlags(i, androidDataDocumentInitialUri());
    i.putExtra(Intent.EXTRA_TITLE, filename);
    startActivityForResult(i, CREATE);
  }

  String display(Uri u) {
    try (Cursor c = getContentResolver().query(u, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
      if (c != null && c.moveToFirst()) {
        String disp = c.getString(0);
        if (disp != null && !disp.isEmpty()) return disp;
      }
    } catch (Exception ignored) {
    }
    String s = u.getLastPathSegment();
    if (s == null) return "Opened file";
    int slash = s.lastIndexOf('/');
    int colon = s.lastIndexOf(':');
    int idx = Math.max(slash, colon);
    return idx >= 0 ? s.substring(idx + 1) : s;
  }

  void read(Uri u) {
    try (InputStream in = getContentResolver().openInputStream(u);
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      if (in == null) throw new IOException("No read access");
      byte[] b = new byte[8192];
      int n;
      while ((n = in.read(b)) > 0) out.write(b, 0, n);
      editor.setText(new String(out.toByteArray(), StandardCharsets.UTF_8));
      uri = u;
      filename = display(u);
      name.setText(filename);
      dirty = false;
      boolean writable = hasWriteAccess(u);
      setStatus(
          writable
              ? "Opened (writable) | " + permissionSummary(u)
              : "Opened read-only (no write grant) | " + permissionSummary(u));
    } catch (Exception e) {
      setStatus("Open failed: " + e.getMessage() + " | " + permissionSummary(u));
    }
  }

  void write(Uri u) {
    String content = editor.getText().toString();
    try {
      ParcelFileDescriptor pfd = null;
      try {
        pfd = getContentResolver().openFileDescriptor(u, "rw");
      } catch (SecurityException denied) {
        throw denied;
      } catch (FileNotFoundException | UnsupportedOperationException | IllegalArgumentException unsupportedMode) {
        Log.w("QuickEditPlus", "Provider rejected rw descriptor mode; trying writable stream mode", unsupportedMode);
        try (OutputStream out = getContentResolver().openOutputStream(u, "wt")) {
          if (out == null) throw new IOException("Provider returned no writable output stream");
          out.write(content.getBytes(StandardCharsets.UTF_8));
          out.flush();
        }
        markSaved(u);
        return;
      }
      if (pfd == null) throw new IOException("Provider returned no writable file descriptor");
      try (ParcelFileDescriptor.AutoCloseOutputStream out =
          new ParcelFileDescriptor.AutoCloseOutputStream(pfd)) {
        out.getChannel().truncate(0);
        out.write(content.getBytes(StandardCharsets.UTF_8));
        out.flush();
        out.getFD().sync();
      }
      markSaved(u);
    } catch (Exception e) {
      String details = permissionSummary(u);
      Log.e("QuickEditPlus", "Save failed; " + details, e);
      setStatus("Save failed: " + e.getClass().getSimpleName() + " | " + details);
      Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
    }
  }

  void markSaved(Uri u) {
    uri = u;
    filename = display(u);
    name.setText(filename);
    dirty = false;
    setStatus("Saved");
    Toast.makeText(this, "File saved", Toast.LENGTH_SHORT).show();
  }

  boolean hasPersistedWrite(Uri u) {
    if (u == null) return false;
    try {
      for (UriPermission p : getContentResolver().getPersistedUriPermissions()) {
        if (u.equals(p.getUri()) && p.isWritePermission()) return true;
        if (DocumentsContract.isTreeUri(p.getUri())
            && u.toString().startsWith(p.getUri().toString())
            && p.isWritePermission()) {
          return true;
        }
      }
    } catch (Exception ignored) {
    }
    return false;
  }

  void captureIntentAccess(Intent i, Uri u) {
    incomingAction = i.getAction();
    incomingFlags = i.getFlags();
    writeGranted = (incomingFlags & Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0;
    int persistModes =
        incomingFlags
            & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
    if (persistModes == 0 && (incomingFlags & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0) {
      persistModes = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    }
    if ((incomingFlags & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0 && persistModes != 0) {
      try {
        getContentResolver().takePersistableUriPermission(u, persistModes);
      } catch (Exception e) {
        Log.w("QuickEditPlus", "Could not retain URI grant", e);
      }
    }
    Log.i(
        "QuickEditPlus",
        "Incoming document action="
            + incomingAction
            + " flags=0x"
            + Integer.toHexString(incomingFlags)
            + " writeGrant="
            + writeGranted
            + " activeWrite="
            + (checkUriPermission(
                    u,
                    android.os.Process.myPid(),
                    android.os.Process.myUid(),
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                == android.content.pm.PackageManager.PERMISSION_GRANTED)
            + " persistedWrite="
            + hasPersistedWrite(u));
  }

  void checkJson() {
    String s = editor.getText().toString().trim();
    try {
      if (s.startsWith("{")) editor.setText(new JSONObject(s).toString(2));
      else if (s.startsWith("[")) editor.setText(new JSONArray(s).toString(2));
      else throw new JSONException("Expected an object or array");
      dirty = true;
      setStatus("Valid JSON \u2713 formatted");
    } catch (Exception e) {
      setStatus("JSON error: " + e.getMessage());
    }
  }

  void handle(Intent i) {
    if (i == null) return;
    Uri u = i.getData();
    if (u != null && (Intent.ACTION_VIEW.equals(i.getAction()) || Intent.ACTION_EDIT.equals(i.getAction()))) {
      captureIntentAccess(i, u);
      read(u);
    } else if (Intent.ACTION_SEND.equals(i.getAction())) {
      Object x = i.getParcelableExtra(Intent.EXTRA_STREAM);
      if (x instanceof Uri) read((Uri) x);
      else {
        CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (t != null) editor.setText(t);
      }
    }
  }

  protected void onActivityResult(int r, int c, Intent d) {
    super.onActivityResult(r, c, d);
    if (c != RESULT_OK || d == null || d.getData() == null) return;
    Uri u = d.getData();
    if (r == OPEN_TREE) {
      captureIntentAccess(d, u);
      saveTreeUri(u);
      setStatus("Folder access granted: " + DocumentsContract.getTreeDocumentId(u));
      showTreeBrowser(u, DocumentsContract.getTreeDocumentId(u));
      return;
    }
    if (r == OPEN || r == CREATE || r == REEDIT) {
      captureIntentAccess(d, u);
      if (r == OPEN) read(u);
      else write(u);
    }
  }

  public void onBackPressed() {
    if (dirty)
      new AlertDialog.Builder(this)
          .setTitle("Unsaved changes")
          .setMessage("Save before closing?")
          .setNegativeButton("Discard", (d, w) -> finish())
          .setNeutralButton("Cancel", null)
          .setPositiveButton("Save", (d, w) -> save())
          .show();
    else super.onBackPressed();
  }
}
