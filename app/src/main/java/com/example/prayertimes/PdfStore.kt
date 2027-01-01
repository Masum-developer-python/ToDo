package com.example.prayertimes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** ক্লাস মোডের পিডিএফ: একটি ফোল্ডার (Storage Access Framework) থেকে তালিকা, আর PdfRenderer দিয়ে পৃষ্ঠা আঁকা */
object PdfStore {
    private var curName = ""
    private var pfd: ParcelFileDescriptor? = null
    private var rend: PdfRenderer? = null
    private val index = HashMap<String, String>()

    @Synchronized
    fun reset() {
        closeDoc()
        index.clear()
    }

    @Synchronized
    private fun closeDoc() {
        try { rend?.close() } catch (e: Exception) { }
        try { pfd?.close() } catch (e: Exception) { }
        rend = null
        pfd = null
        curName = ""
    }

    @Synchronized
    fun closeAll() = closeDoc()

    /** ফোল্ডার (ও দুই স্তর ভেতরের সাবফোল্ডার) থেকে পিডিএফের তালিকা: [{n: নাম/পথ, id}] */
    @Synchronized
    fun list(ctx: Context): String {
        val out = JSONArray()
        index.clear()
        val tree = Prefs.pdfTree(ctx)?.let { android.net.Uri.parse(it) } ?: return out.toString()
        try {
            walk(ctx, tree, DocumentsContract.getTreeDocumentId(tree), "", 0, out)
        } catch (e: Exception) { }
        return out.toString()
    }

    private fun walk(ctx: Context, tree: android.net.Uri, docId: String, prefix: String, depth: Int, out: JSONArray) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        ctx.contentResolver.query(children, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val mime = c.getString(2) ?: ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (depth < 2) walk(ctx, tree, id, "$prefix$name/", depth + 1, out)
                } else if (mime == "application/pdf" || name.lowercase().endsWith(".pdf")) {
                    index[prefix + name] = id
                    out.put(JSONObject().put("n", prefix + name).put("id", id))
                }
            }
        }
    }

    private fun open(ctx: Context, name: String) {
        if (name == curName && rend != null) return
        closeDoc()
        if (index.isEmpty()) list(ctx)
        val id = index[name] ?: throw IllegalStateException("ফাইল নেই")
        val tree = Prefs.pdfTree(ctx)?.let { android.net.Uri.parse(it) } ?: throw IllegalStateException("ফোল্ডার নেই")
        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
        val fd = ctx.contentResolver.openFileDescriptor(uri, "r") ?: throw IllegalStateException("খোলা যায়নি")
        pfd = fd
        rend = PdfRenderer(fd)
        curName = name
    }

    /** পৃষ্ঠা (০ থেকে শুরু) JPEG data-URL হিসেবে; ফল: {ok, d, n} */
    @Synchronized
    fun render(ctx: Context, name: String, page: Int, width: Int): JSONObject {
        val res = JSONObject()
        try {
            open(ctx, name)
            val r = rend ?: return res.put("ok", false).put("d", "ফাইল খোলা যায়নি").put("n", 0)
            val n = r.pageCount
            if (page < 0 || page >= n) return res.put("ok", false).put("d", "এই পৃষ্ঠা নেই (মোট $n পৃষ্ঠা)").put("n", n)
            val w = width.coerceIn(300, 1500)
            val pg = r.openPage(page)
            try {
                val h = (w.toLong() * pg.height / pg.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val bo = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, bo)
                bmp.recycle()
                res.put("ok", true).put("n", n)
                    .put("d", "data:image/jpeg;base64," + Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP))
            } finally {
                pg.close()
            }
        } catch (e: Exception) {
            closeDoc()
            res.put("ok", false).put("d", "পৃষ্ঠা আঁকা যায়নি: " + (e.message ?: "")).put("n", 0)
        }
        return res
    }
}
