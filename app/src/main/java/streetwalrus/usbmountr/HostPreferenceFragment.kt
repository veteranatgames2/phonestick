package streetwalrus.usbmountr

import android.os.Bundle
import androidx.preference.PreferenceFragmentCompat

class HostPreferenceFragment : PreferenceFragmentCompat() {
    private val TAG = "HostPreferenceFragment"

    val SOURCE_KEY = "host_source_file"
    val RO_KEY = "host_ro"

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.host_preferences, rootKey)
    }
}