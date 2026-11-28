package podbor.app.xray

import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.system.OsConstants
import androidx.annotation.RequiresApi
import arrow.core.Either
import libXray.ProcessFinder
import java.net.InetSocketAddress

/**
 * Чьё соединение из TUN для правила `process` Xray: libXray спрашивает UID, правило сравнивает его числом.
 *
 * Ниже API 30 сначала проверяется `/proc/net/tcp|udp`; если соединение там не найдено, используется
 * [ConnectivityManager.getConnectionOwnerUid]. Начиная с API 30 используется только он; API отвечает
 * UID возвращается только для соединений этого VPN-приложения.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class OwnerUidFinder(private val cm: ConnectivityManager) : ProcessFinder {

    override fun findProcessByConnection(network: String, srcIP: String, srcPort: Long, destIP: String, destPort: Long): Long {
        val protocol = when (network) {
            "tcp" -> OsConstants.IPPROTO_TCP
            "udp" -> OsConstants.IPPROTO_UDP
            else -> return Process.INVALID_UID.toLong()
        }
        // SecurityException — VPN уже не наш (отозван между соединением и вопросом): чьё — неизвестно.
        return Either.catch {
            cm.getConnectionOwnerUid(protocol, InetSocketAddress(srcIP, srcPort.toInt()), InetSocketAddress(destIP, destPort.toInt()))
        }.fold({ Process.INVALID_UID.toLong() }, { it.toLong() })
    }
}

/** Ниже API 29 спросить систему нечем: остаётся разбор `/proc/net/tcp|udp` внутри libXray, при его неудаче — «не знаю». */
private object NoOwner : ProcessFinder {
    override fun findProcessByConnection(network: String, srcIP: String, srcPort: Long, destIP: String, destPort: Long): Long =
        Process.INVALID_UID.toLong()
}

/** Регистрация на процесс (Go-рантайм один): до первого runXray. SDK передаётся libXray — по нему он выбирает `/proc`. */
fun registerOwnerFinder(cm: ConnectivityManager) {
    val finder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) OwnerUidFinder(cm) else NoOwner
    libXray.LibXray.registerProcessFinder(finder, Build.VERSION.SDK_INT.toLong())
}
