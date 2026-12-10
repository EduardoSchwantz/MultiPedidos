package com.multipedidos.app.util

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSUUID
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeIntervalSince1970

actual fun gerarUuid(): String = NSUUID().UUIDString

actual fun agoraMillis(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()

actual fun formatarDataHora(millis: Long): String {
    val formatter = NSDateFormatter().apply {
        dateFormat = "dd/MM/yyyy HH:mm"
        locale = NSLocale(localeIdentifier = "pt_BR")
    }
    val date = NSDate.dateWithTimeIntervalSince1970(millis / 1000.0)
    return formatter.stringFromDate(date)
}