package com.massi.ristorante

import android.os.Handler
import android.os.Looper
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL

/* Collegamento al registratore telematico (cassa vera) via Wi-Fi.
   Protocollo Epson FPMate (registratori Epson RT: FP-81 II RT, FP-90 III RT e compatibili):
   l'app manda lo scontrino alla cassa, che lo stampa e lo trasmette all'Agenzia delle Entrate. */
object Rt {
    private fun x(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;").take(38).uppercase()
    private fun n(v: Double) = "%.2f".format(v).replace('.', ',')
    private fun busta(corpo: String) = "<?xml version=\"1.0\" encoding=\"utf-8\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body>$corpo</s:Body></s:Envelope>"
    private fun pagamento(metodo: String, imp: Double) =
        if (elettronico(metodo)) "<printRecTotal operator=\"1\" description=\"${x(metodo)}\" payment=\"${n(imp)}\" paymentType=\"2\" index=\"1\" justification=\"1\" />"
        else "<printRecTotal operator=\"1\" description=\"CONTANTI\" payment=\"${n(imp)}\" paymentType=\"0\" index=\"0\" justification=\"1\" />"

    /* scontrino intero, oppure (parte != null) una sola quota del conto */
    fun scontrino(o: Ordine, metodo: String, parte: Double?, chi: String = "QUOTA CONTO") {
        val sb = StringBuilder("<printerFiscalReceipt><beginFiscalReceipt operator=\"1\" />")
        if (parte != null) {
            sb.append("<printRecItem operator=\"1\" description=\"${x(chi)}\" quantity=\"1\" unitPrice=\"${n(parte)}\" department=\"1\" justification=\"1\" />")
            sb.append(pagamento(metodo, parte))
        } else {
            val tt = totali(o)
            o.righe.forEach { sb.append("<printRecItem operator=\"1\" description=\"${x(it.nome)}\" quantity=\"${it.qta}\" unitPrice=\"${n(it.prezzo)}\" department=\"1\" justification=\"1\" />") }
            if (tt.cop > 0) sb.append("<printRecItem operator=\"1\" description=\"COPERTO\" quantity=\"${o.coperti}\" unitPrice=\"${n(Store.d.loc.coperto)}\" department=\"1\" justification=\"1\" />")
            if (tt.sconto > 0.004) sb.append("<printRecSubtotalAdjustment operator=\"1\" adjustmentType=\"1\" description=\"SCONTO\" amount=\"${n(tt.sconto)}\" justification=\"1\" />")
            sb.append(pagamento(metodo, tt.tot))
        }
        sb.append("<endFiscalReceipt operator=\"1\" /></printerFiscalReceipt>")
        manda(busta(sb.toString()), "🧾 Scontrino stampato dalla cassa")
    }

    fun prova() = manda(busta("<printerCommand><queryPrinterStatus operator=\"1\" statusType=\"1\" /></printerCommand>"), "✅ Cassa collegata")

    private fun manda(xml: String, ok: String) {
        val ip = Store.d.loc.rtIp?.trim().orEmpty()
        if (ip.isEmpty()) { Ui.toast("Scrivi l'indirizzo della cassa nelle impostazioni"); return }
        val main = Handler(Looper.getMainLooper())
        Thread {
            val esito = try {
                val c = URL("http://$ip/cgi-bin/fpmate.cgi?devid=local_printer&timeout=10000").openConnection() as HttpURLConnection
                c.connectTimeout = 5000; c.readTimeout = 15000; c.requestMethod = "POST"; c.doOutput = true
                c.setRequestProperty("Content-Type", "text/xml; charset=utf-8")
                c.outputStream.use { it.write(xml.toByteArray()) }
                val r = c.inputStream.bufferedReader().use { it.readText() }
                if (r.contains("success=\"true\"")) ok else "La cassa ha risposto con un errore: controlla carta e stato"
            } catch (e: Exception) { Log.w("Tavola", "cassa: $e"); "Cassa non raggiungibile ($ip): stessa rete Wi-Fi?" }
            main.post { Ui.toast(esito) }
        }.start()
    }
}
