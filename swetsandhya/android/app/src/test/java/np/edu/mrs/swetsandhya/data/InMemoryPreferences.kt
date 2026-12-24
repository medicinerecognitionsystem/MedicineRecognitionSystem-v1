package np.edu.mrs.swetsandhya.data

import android.content.SharedPreferences
import java.lang.reflect.Proxy

/** Preferences for tests: only the calls [ServerAddress] makes, kept in a map. */
fun inMemoryPreferences(): SharedPreferences {
    val values = mutableMapOf<Any?, Any?>()
    lateinit var editor: SharedPreferences.Editor
    editor = fake { method, args ->
        when (method) {
            "putString" -> editor.also { values[args[0]] = args[1] }
            "apply" -> null
            else -> error("Not faked: $method")
        }
    }
    return fake { method, args ->
        when (method) {
            "getString" -> values[args[0]] ?: args[1]
            "edit" -> editor
            else -> error("Not faked: $method")
        }
    }
}

private inline fun <reified T> fake(crossinline answer: (String, Array<Any?>) -> Any?): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
        answer(method.name, args ?: emptyArray())
    } as T
