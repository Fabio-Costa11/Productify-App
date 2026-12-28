package com.fjvc.productify

import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.fjvc.productify.databinding.EmptyStateViewBinding

/** Duração do fade dos estados vazios: curta, só para não "saltarem" para o ecrã. */
private const val FADE_IN_DURATION_MS = 200L

/**
 * Mostra a vista com um fade curto quando passa de escondida a visível; esconde-a de imediato.
 * Se já estiver no estado pedido, não faz nada (as listas são atualizadas muitas vezes).
 */
fun View.setVisibleWithFade(visible: Boolean) {
    if (visible) {
        if (isVisible) return
        alpha = 0f
        isVisible = true
        animate().alpha(1f).setDuration(FADE_IN_DURATION_MS).start()
    } else {
        animate().cancel()
        alpha = 1f
        isVisible = false
    }
}

/**
 * Preenche o estado vazio comum (layout empty_state_view): ícone, título, frase de ajuda e,
 * se [actionText] e [onAction] forem dados, um botão de ação.
 */
fun EmptyStateViewBinding.bind(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes message: Int,
    @StringRes actionText: Int? = null,
    onAction: (() -> Unit)? = null
) {
    emptyStateImage.setImageResource(icon)
    emptyStateTitle.setText(title)
    emptyStateMessage.setText(message)
    if (actionText != null && onAction != null) {
        emptyStateAction.setText(actionText)
        emptyStateAction.setOnClickListener { onAction() }
        emptyStateAction.isVisible = true
    } else {
        emptyStateAction.setOnClickListener(null)
        emptyStateAction.isVisible = false
    }
}
