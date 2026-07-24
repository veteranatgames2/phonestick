package streetwalrus.usbmountr

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

class ImageChooserActivity : AppCompatActivity() {
    @Suppress("unused")
    private val TAG = "ImageChooserActivity"

    private var directory = File("/")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        directory = filesDir
        setContentView(R.layout.activity_image_chooser)
        actionBar?.setDisplayHomeAsUpEnabled(true)

        val recyclerView = findViewById<RecyclerView>(R.id.recycler_view)
        recyclerView.layoutManager = LinearLayoutManager(applicationContext)
        recyclerView.itemAnimator = DefaultItemAnimator()
        recyclerView.addItemDecoration(DividerItemDecoration(this, LinearLayoutManager.VERTICAL))

        val adapter = ImageFilesAdapter(directory, this)
        recyclerView.adapter = adapter
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_image_chooser, menu)
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when(item.itemId) {
            R.id.image_chooser_add -> {
                val intent = Intent(Intent.ACTION_GET_CONTENT)
                intent.addCategory(Intent.CATEGORY_OPENABLE)
                intent.type = "*/*"
                intent.putExtra(Intent.EXTRA_LOCAL_ONLY, true)

                startActivityForResult(intent, -1)

                return true
            }
            else -> {
                return super.onOptionsItemSelected(item)
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if(resultCode == RESULT_CANCELED) return
        val uri = data?.data ?: return
        copyFileWithProgress(uri)
        Log.d(TAG, "onActivityResult")
    }

    private fun copyFileWithProgress(uri: Uri) {
        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        progressBar.isIndeterminate = true

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.image_chooser_copying_dialog)
            .setView(progressBar)
            .setCancelable(false)
            .create()

        var copyJob: Job? = null
        dialog.setOnDismissListener { copyJob?.cancel() }
        dialog.show()

        copyJob = lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val contentResolver = contentResolver
                    var totalSize = 0L
                    val statSize = contentResolver.openFileDescriptor(uri, "r")!!.statSize
                    totalSize = if (statSize == -1L) -1L else statSize

                    var filename: String = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)!!.use {
                        it.moveToFirst()
                        it.getString(it.getColumnIndex(OpenableColumns.DISPLAY_NAME))
                    }
                    filename = filename.replace('/', '_')

                    if (File(directory, filename).exists()) {
                        var i = 1
                        val index = filename.findLastAnyOf(listOf("."))?.first ?: filename.length
                        val basename = filename.substring(0, index)
                        val extension = filename.substring(index, filename.length)
                        do {
                            filename = "%s.%d%s".format(basename, i, extension)
                            i++
                        } while (File(directory, filename).exists())
                    }

                    contentResolver.openFileDescriptor(uri, "r")!!.use { pfd ->
                        FileInputStream(pfd.fileDescriptor).use { fileInputStream ->
                            File(directory, filename).outputStream().use { fileOutputStream ->
                                val buffer = ByteArray(1 shl 14)
                                var transferred = 0L
                                var counter = 0
                                while (isActive) {
                                    val readBytes = fileInputStream.read(buffer)
                                    if (readBytes <= 0) break
                                    fileOutputStream.write(buffer, 0, readBytes)
                                    transferred += readBytes
                                    counter++
                                    if (counter % 10 == 0) {
                                        val prog = (transferred shr 10).toInt()
                                        val max = (totalSize shr 10).toInt()
                                        withContext(Dispatchers.Main) {
                                            progressBar.max = max
                                            progressBar.progress = prog
                                            progressBar.isIndeterminate = max <= 0
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    if (dialog.isShowing) dialog.dismiss()
                }
            }
        }
    }
}
