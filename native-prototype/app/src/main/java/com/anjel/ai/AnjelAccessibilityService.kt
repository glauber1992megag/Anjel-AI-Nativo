package com.anjel.ai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Serviço de acessibilidade do protótipo Anjel-AI.
 *
 * O que ele faz:
 * - lista textos clicáveis na tela atual;
 * - toca num nó pelo texto exato;
 * - abre um app pelo nome do pacote;
 * - volta (botão Voltar) e rola a tela.
 *
 * O que ele NUNCA faz:
 * - nunca envia mensagens sozinho no WhatsApp ou em outro app;
 * - nunca toca em botão de pagamento/confirmação sem a confirmação
 *   explícita do usuário na tela do chat (a MainActivity bloqueia
 *   esses textos e só executa após Confirmar);
 * - nunca lê telas de apps de banco (ver [isBankingApp]).
 *
 * A MainActivity só chama estes métodos depois que o usuário
 * confirma a ação proposta. Nenhuma execução é automática.
 */
class AnjelAccessibilityService : AccessibilityService() {

    companion object {
        // Instância atual do serviço, para a MainActivity chamar.
        // Protótipo: simples e direto; num app final, use um canal mais seguro.
        var instance: AnjelAccessibilityService? = null
            private set

        // Textos que o protótipo se recusa a tocar sozinho.
        // O usuário pode tocar neles manualmente, na tela do celular.
        private val blockedTapTexts = listOf(
            "pagar", "confirmar pagamento", "confirmar compra",
            "comprar agora", "enviar pagamento"
        )

        // Pistas simples de app de banco pelo nome do pacote.
        // Não é uma lista completa: na dúvida, não leia a tela.
        private val bankingHints = listOf(
            "bank", "banco", "itau", "bradesco", "nubank",
            "caixa", "santander", "inter", "picpay"
        )
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            // Espera um pouco entre eventos para não floodar.
            notificationTimeout = 100
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Protótipo: não reage sozinho a eventos. Só age quando a
        // MainActivity pede, após confirmação do usuário.
    }

    override fun onInterrupt() {
        // Nada a limpar neste protótipo.
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance == this) instance = null
    }

    /** Pacote do app que está na frente agora, ou null. */
    fun currentPackage(): String? =
        rootInActiveWindow?.packageName?.toString()

    /** Verdadeiro se o app em primeiro plano parece ser de banco. */
    fun isBankingApp(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        val lower = packageName.lowercase()
        return bankingHints.any { lower.contains(it) }
    }

    /**
     * Lista os textos dos nós clicáveis da tela atual.
     * Devolve lista vazia se for tela de banco ou se não houver raiz.
     */
    fun listClickableTexts(): List<String> {
        val root = rootInActiveWindow ?: return emptyList()
        if (isBankingApp(root.packageName?.toString())) return emptyList()
        val found = mutableListOf<String>()
        collectClickable(root, found)
        return found.distinct().take(50)
    }

    private fun collectClickable(node: AccessibilityNodeInfo, out: MutableList<String>) {
        val text = node.text?.toString()?.trim().orEmpty()
        val description = node.contentDescription?.toString()?.trim().orEmpty()
        if (node.isClickable) {
            val label = text.ifBlank { description }
            if (label.isNotBlank()) out.add(label)
        }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { collectClickable(it, out) }
        }
    }

    /**
     * Toca no primeiro nó clicável cujo texto seja exatamente [text].
     * Recusa textos bloqueados (pagamento/confirmação).
     */
    fun tapByText(text: String): Boolean {
        val lower = text.trim().lowercase()
        if (blockedTapTexts.any { lower.contains(it) }) return false
        val root = rootInActiveWindow ?: return false
        if (isBankingApp(root.packageName?.toString())) return false
        return tapRecursive(root, text.trim())
    }

    private fun tapRecursive(node: AccessibilityNodeInfo, text: String): Boolean {
        val nodeText = node.text?.toString()?.trim().orEmpty()
        if (node.isClickable && nodeText == text) {
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (tapRecursive(child, text)) return true
        }
        return false
    }

    /** Abre um app instalado pelo nome do pacote, ex.: com.google.android.apps.maps */
    fun openApp(packageName: String): Boolean {
        return try {
            val intent = packageManager.getLaunchIntentForPackage(packageName)
                ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Volta, como o botão Voltar do sistema. */
    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    /** Rola a tela para frente (true) ou para trás (false). */
    fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        if (isBankingApp(root.packageName?.toString())) return false
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        return scrollRecursive(root, action)
    }

    private fun scrollRecursive(node: AccessibilityNodeInfo, action: Int): Boolean {
        if (node.isScrollable && node.performAction(action)) return true
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (scrollRecursive(child, action)) return true
        }
        return false
    }
}
