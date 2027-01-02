package com.leftovers.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.leftovers.app.R
import com.leftovers.app.data.Palette
import com.leftovers.app.ui.icons.Lucide
import java.text.Normalizer

/**
 * Settings' pages, like a phone's: each category opens a page of its own, and the search finds a setting by its
 * name or a word for it. The titles here are the rows' own, so search (and Help) can open the page and light the row.
 */
object SettingsIndex {
    const val APPEARANCE = "Appearance"
    const val SECURITY = "Security"
    const val REMINDERS = "Reminders & alerts"
    const val DETECTION = "Payment detection"
    const val PAID = "Getting paid"
    const val AI = "AI assistant"
    const val GENERAL = "General"
    const val DATA = "Backup & data"
    const val SYNC = "Sync"
    const val ABOUT = "About"

    /** [color]: its icon's, so each category is found by colour as much as by name, as on a phone. */
    class Page(
        val title: String,
        val icon: ImageVector,
        val summary: String,
        val color: Long,
        @StringRes val titleRes: Int,
        @StringRes val summaryRes: Int,
    )

    /** [row]: false for a setting with no row of its own to light up (the page opens at its top). */
    class Entry(
        val title: String,
        val page: String,
        val icon: ImageVector,
        val words: String = "",
        val row: Boolean = true,
        @StringRes val titleRes: Int,
    )

    /**
     * The categories in groups that go together, each group a card of its own: how the app counts and looks, what it
     * does for you, where your data is kept, and the app itself.
     */
    val groups: List<List<Page>> by lazy {
        listOf(
            listOf(
                Page(GENERAL, Lucide.SlidersHorizontal, "Language, currency, categories, accounts", Palette.SLATE, R.string.set_page_general, R.string.set_page_general_summary),
                Page(APPEARANCE, Lucide.Palette, "Theme, background, glass, widgets", Palette.LILAC, R.string.set_page_appearance, R.string.set_page_appearance_summary),
            ),
            listOf(
                Page(DETECTION, Lucide.Smartphone, "Bank SMS, payment apps, email", Palette.MINT, R.string.set_page_detection, R.string.set_page_detection_summary),
                Page(PAID, Lucide.HandCoins, "UPI ID or other ways friends pay you back", Palette.LIME, R.string.set_page_paid, R.string.set_page_paid_summary),
                Page(REMINDERS, Lucide.Bell, "Daily reminder, bills, budget alerts", Palette.AMBER, R.string.set_page_reminders, R.string.set_page_reminders_summary),
                Page(AI, Lucide.BotMessageSquare, "", Palette.IRIS, R.string.set_page_ai, R.string.set_ai_not_connected),
            ),
            listOf(
                Page(SECURITY, Lucide.Shield, "App lock, hide amounts, screenshots", Palette.CORAL, R.string.set_page_security, R.string.set_page_security_summary),
                Page(DATA, Lucide.Download, "Backups, import, export, deleted entries", Palette.SKY, R.string.set_page_data, R.string.set_page_data_summary),
                Page(SYNC, Lucide.Repeat, "Between your devices", Palette.TEAL, R.string.set_page_sync, R.string.set_page_sync_summary),
            ),
            listOf(Page(ABOUT, Lucide.Info, "Version, updates, feedback", Palette.SAND, R.string.set_page_about, R.string.set_page_about_summary)),
        )
    }

    val pages: List<Page> by lazy { groups.flatten() }

    /** A page's colour, for its settings in search results. */
    fun colorOf(page: String): Long = pages.firstOrNull { it.title == page }?.color ?: Palette.SLATE

    val entries: List<Entry> by lazy {
        listOf(
            Entry("Theme", APPEARANCE, Lucide.Moon, "tema oscuro claro sistema automatico modo noche apariencia dark light system automatic mode night", row = false, titleRes = R.string.set_entry_theme),
            Entry("Display size", APPEARANCE, Lucide.SlidersHorizontal, "tamano de pantalla grande pequeno estandar fuente texto zoom escala bigger smaller large small standard medium zoom text font scale", titleRes = R.string.set_row_display_size),
            Entry("Background", APPEARANCE, Lucide.Palette, "fondo foto imagen pantalla brillo glow photo wallpaper picture plain", row = false, titleRes = R.string.set_entry_background),
            Entry("Accent from wallpaper", APPEARANCE, Lucide.Palette, "color del fondo de pantalla acento dinamico material you colour color dynamic", titleRes = R.string.set_row_accent_wallpaper),
            Entry("Glass effects", APPEARANCE, Lucide.Droplet, "efectos de cristal desenfoque transparente liquido esmerilado bateria blur transparent liquid battery", titleRes = R.string.set_row_glass_effects),
            Entry("Pure black (AMOLED)", APPEARANCE, Lucide.Moon, "negro puro amoled oled oscuro bateria dark battery", titleRes = R.string.set_row_pure_black),
            Entry("Time", APPEARANCE, Lucide.CalendarClock, "hora formato reloj 24 horas 12 am pm 24 hour 12 clock format", titleRes = R.string.set_row_time),
            Entry("Home screen widgets", APPEARANCE, Lucide.Palette, "widgets de inicio pantalla widget launcher", titleRes = R.string.set_row_widgets),
            Entry("Hide amounts when the app opens", SECURITY, Lucide.EyeOff, "ocultar importes al abrir la app difuminar saldo privacidad ojo seguridad blur balance privacy eye screenshot someone looking", titleRes = R.string.set_row_hide_amounts),
            Entry("App lock", SECURITY, Lucide.Lock, "bloqueo de la app opciones de bloqueo pin contrasena huella rostro biometria seguridad tiempo retraso password fingerprint face biometric privacy lock options lock after timeout delay", titleRes = R.string.set_row_app_lock),
            Entry("Block screenshots", SECURITY, Lucide.Camera, "bloquear capturas de pantalla privacidad recientes grabacion seguridad privacy recent apps screen record allow screenshots app lock", titleRes = R.string.set_row_block_screenshots),
            Entry("Remind me before bills", REMINDERS, Lucide.Repeat, "avisarme antes de los recibos facturas suscripciones vencimiento recordatorio notificacion recurring subscription due notification", titleRes = R.string.set_row_bill_reminders),
            Entry("Daily reminder", REMINDERS, Lucide.Bell, "recordatorio diario recordarmelo a las notificacion registrar cada dia hora notification log every day remind me at time", titleRes = R.string.set_row_daily_reminder),
            Entry("Budget alerts", REMINDERS, Lucide.Bell, "alertas de presupuesto limite aviso notificacion gastar de mas limit overspend notification warning", titleRes = R.string.set_row_budget_alerts),
            Entry("Detect bank SMS", DETECTION, Lucide.Smartphone, "detectar sms bancarios mensajes texto banco automatico deteccion de pagos text message upi automatic", titleRes = R.string.set_row_detect_sms),
            Entry("Add small payments automatically", DETECTION, Lucide.Zap, "anadir pequenos pagos automaticamente hasta limite importe sin preguntar auto sms limit amount without asking up to maximum", titleRes = R.string.set_row_sms_auto_add),
            Entry("Detect payment apps", DETECTION, Lucide.Bell, "detectar apps de pago notificaciones elegir bizum paypal gpay google pay phonepe paytm upi notification which payment apps choose", titleRes = R.string.set_row_detect_apps),
            Entry("Detect payments in email", DETECTION, Lucide.Mail, "detectar pagos en el correo email gmail buzon bandeja outlook mailbox inbox", titleRes = R.string.set_row_detect_email),
            Entry("Detection keywords", DETECTION, Lucide.Tag, "palabras clave de deteccion banco probar un mensaje no detectado bank words test a message not detected", titleRes = R.string.set_row_detection_keywords),
            Entry("UPI ID", PAID, Lucide.Wallet, "id de upi nombre asociado cobrar a amigos vpa gpay phonepe paytm bhim pay me back reminder name on it", titleRes = R.string.set_row_upi_id),
            Entry("Payment link or bank details", PAID, Lucide.ExternalLink, "enlace de pago o datos bancarios iban cuenta transferencia paypal revolut wise venmo cash app monzo pay me back account sort code swift bic transfer bank", titleRes = R.string.set_row_pay_link_bank),
            Entry("Add how to pay me", PAID, Lucide.Bell, "anadir como pagarme recordar dinero pendiente compartir datos de pago remind money owed share payment details", titleRes = R.string.set_row_add_how_to_pay),
            Entry("Add app link", PAID, Lucide.Link, "anadir enlace de la app tarjeta vista previa whatsapp mensaje url compartir link preview card message share", titleRes = R.string.set_row_add_app_link),
            Entry("Language", GENERAL, Lucide.Globe, "idioma espanol english lenguaje lengua spanish", titleRes = R.string.settings_language_title),
            Entry("Currency", GENERAL, Lucide.Coins, "divisa moneda euro dolar libra simbolo dinero rupee dollar symbol money", titleRes = R.string.set_row_currency),
            Entry("Show exact amounts", GENERAL, Lucide.Banknote, "importes exactos mostrar decimales centimos redondeo redondear exacto decimals cents paise rounded round exact two 2", titleRes = R.string.set_row_exact_amounts),
            Entry("Show a split bill as one entry", GENERAL, Lucide.Split, "mostrar una cuenta dividida como un solo movimiento dividir amigos partes split friends parts", titleRes = R.string.set_row_split_bill),
            Entry("Categories", GENERAL, Lucide.Tag, "categorias iconos necesidades deseos ocultar icons needs wants hide", titleRes = R.string.set_row_categories),
            Entry("Accounts", GENERAL, Lucide.Wallet, "cuentas efectivo banco tarjeta saldo prestamo inversiones patrimonio activos pasivos cash bank card balance loan investments net worth assets liabilities", titleRes = R.string.set_row_accounts),
            Entry("Sounds", GENERAL, Lucide.Volume2, "sonidos sonido audio clic toque tono ruido volumen suave normal alto silenciar timbre sound click tap tick chime noise volume quiet normal loud mute silent ringer asmr", titleRes = R.string.set_row_sounds),
            Entry("Haptic feedback", GENERAL, Lucide.Vibrate, "vibracion respuesta haptica vibrar tacto pulso motor baja media alta haptics vibration vibrate feel tick buzz motor low medium high touch", titleRes = R.string.set_row_haptics),
            Entry("Back up", DATA, Lucide.Download, "copia de seguridad respaldo guardar archivo google drive backup save file", titleRes = R.string.set_row_backup),
            Entry("Restore", DATA, Lucide.Repeat, "restaurar copia de seguridad archivo cargar importar backup file load", titleRes = R.string.set_row_restore),
            Entry("Deleted entries", DATA, Lucide.History, "movimientos eliminados papelera basura deshacer recuperar restaurar trash bin undo restore recover", titleRes = R.string.set_row_deleted),
            Entry("Automatic backup", DATA, Lucide.CalendarClock, "copia de seguridad automatica diaria semanal mensual carpeta hacer copia ahora backup daily weekly monthly folder back up now", titleRes = R.string.set_row_auto_backup),
            Entry("Password-protect backups", DATA, Lucide.Lock, "proteger copias con contrasena cifrar encriptar copia de seguridad encrypt backup", titleRes = R.string.set_row_backup_password),
            Entry("Include photos in backups", DATA, Lucide.Camera, "incluir fotos en las copias tickets recibos imagenes copia de seguridad receipt pictures backup", titleRes = R.string.set_row_backup_photos),
            Entry("Export to CSV", DATA, Lucide.ReceiptText, "exportar a csv excel hojas de calculo sheets spreadsheet", titleRes = R.string.set_row_export_csv),
            Entry("Import entries", DATA, Lucide.Download, "importar movimientos extractos pdf csv otras apps banco importado quitar statement other apps bank imported remove", titleRes = R.string.set_row_import),
            Entry("Delete all entries", DATA, Lucide.Trash2, "eliminar todos los movimientos borrar vaciar limpiar todo transacciones erase wipe clear remove everything transactions", row = false, titleRes = R.string.set_row_delete_all),
            Entry("Reset app", DATA, Lucide.RotateCcw, "restablecer la app borrar todo empezar de cero fabrica reiniciar erase everything start fresh factory wipe clear", row = false, titleRes = R.string.set_row_reset_app),
            Entry("Sync between devices", SYNC, Lucide.Smartphone, "sincronizar entre dispositivos sincronizacion ahora webdav carpeta servidor dos moviles folder server two phones sync now", titleRes = R.string.set_row_sync),
            Entry("AI assistant", AI, Lucide.BotMessageSquare, "asistente de ia inteligencia artificial chat gemini claude openai clave api api key on this phone", titleRes = R.string.set_page_ai),
            Entry("Report a problem or suggest an idea", ABOUT, Lucide.MessageCircle, "informar de un problema sugerir una idea error fallo comentarios github bug feedback issue", titleRes = R.string.set_row_report_bug),
            Entry("Tell me about new versions", ABOUT, Lucide.Bell, "avisarme de nuevas versiones actualizacion notificacion update notification", titleRes = R.string.set_row_update_notify),
            Entry("Check for a new version", ABOUT, Lucide.Download, "buscar nueva version comprobar actualizacion update", titleRes = R.string.set_row_check_update),
        )
    }

    private fun fold(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(DIACRITICS, "")

    private val DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")

    /** Settings whose name, page or words have every word typed, closest first. */
    fun search(query: String): List<Entry> {
        val words = fold(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val phrase = words.joinToString(" ")
        return entries
            .filter { e ->
                val haystack = fold("${e.title} ${e.page} ${e.words}")
                words.all { w -> haystack.contains(w) }
            }
            .sortedBy { e ->
                // The whole phrase first ("remind me at" is the daily reminder's time, though "Remind me before bills"
                // starts with "remind"), then the first word in the name.
                val t = fold(e.title)
                val w = fold(e.words)
                when {
                    t.startsWith(phrase) -> 0
                    t.contains(phrase) -> 1
                    w.startsWith(phrase) -> 2
                    w.contains(phrase) -> 3
                    t.startsWith(words.first()) -> 4
                    t.contains(words.first()) -> 5
                    else -> 6
                }
            }
    }

    /**
     * The page to open for a path's second part (Help says "Settings → Payment detection → Detect bank SMS"), going by
     * the row when it names one. "bottom" is About; an unknown page name falls back to the row's page, else the list.
     */
    fun pageFor(section: String, row: String?): String? {
        row?.let { r -> entries.firstOrNull { it.title == r }?.let { return it.page } }
        if (section == "bottom") return ABOUT
        return pages.firstOrNull { it.title == section }?.title
    }
}
