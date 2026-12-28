package com.fjvc.productify

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.fjvc.productify.databinding.ActivityOnboardingBinding
import com.fjvc.productify.databinding.ItemOnboardingPageBinding
import com.google.android.material.color.MaterialColors

/**
 * Ecrã de boas-vindas da primeira abertura: três páginas (o que a app faz, privacidade, widget e cópias
 * de segurança). Ao carregar em "Começar", pede a permissão das notificações (Android 13+) e termina com
 * RESULT_OK; ao saltar, termina sem resultado e a MainActivity pede a permissão como antes.
 */
class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding
    private lateinit var pages: List<OnboardingPage>

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Aceite ou não, as boas-vindas terminam; os lembretes continuam a funcionar se aceitar mais tarde.
            finishOnboarding(RESULT_OK)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        pages = listOf(
            OnboardingPage(R.drawable.ic_empty_state_tasks, R.string.onboarding_title_1, R.string.onboarding_message_1),
            OnboardingPage(R.drawable.ic_privacy, R.string.onboarding_title_2, R.string.onboarding_message_2),
            OnboardingPage(
                R.drawable.ic_widgets,
                R.string.onboarding_title_3,
                R.string.onboarding_message_3,
                note = if (needsNotificationPermission()) R.string.onboarding_notifications_note else null
            )
        )

        binding.pager.adapter = OnboardingAdapter(pages)
        setupIndicator()
        binding.pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = updateControls(position)
        })
        updateControls(binding.pager.currentItem)

        binding.skipButton.setOnClickListener { finishOnboarding(RESULT_CANCELED) }
        binding.nextButton.setOnClickListener {
            val position = binding.pager.currentItem
            if (OnboardingPreferences.isLastPage(position, pages.size)) {
                start()
            } else {
                binding.pager.currentItem = position + 1
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val position = binding.pager.currentItem
                if (position > 0) binding.pager.currentItem = position - 1 else finishOnboarding(RESULT_CANCELED)
            }
        })
    }

    private fun start() {
        if (needsNotificationPermission()) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            finishOnboarding(RESULT_OK)
        }
    }

    private fun needsNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

    private fun finishOnboarding(resultCode: Int) {
        OnboardingPreferences.markDone(PreferenceManager.getDefaultSharedPreferences(this))
        setResult(resultCode)
        finish()
    }

    private fun setupIndicator() {
        val size = resources.getDimensionPixelSize(R.dimen.onboarding_dot_size)
        val gap = resources.getDimensionPixelSize(R.dimen.onboarding_dot_gap)
        repeat(pages.size) {
            val dot = View(this).apply {
                setBackgroundResource(R.drawable.bg_page_indicator_dot)
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginStart = gap
                    marginEnd = gap
                }
            }
            binding.pageIndicator.addView(dot)
        }
    }

    private fun updateControls(position: Int) {
        val isLast = OnboardingPreferences.isLastPage(position, pages.size)
        binding.nextButton.setText(if (isLast) R.string.onboarding_start else R.string.onboarding_next)
        // INVISIBLE (e não GONE) para os outros elementos não mudarem de sítio na última página.
        binding.skipButton.visibility = if (isLast) View.INVISIBLE else View.VISIBLE

        val size = resources.getDimensionPixelSize(R.dimen.onboarding_dot_size)
        val activeWidth = resources.getDimensionPixelSize(R.dimen.onboarding_dot_active_width)
        val active = MaterialColors.getColor(binding.pageIndicator, androidx.appcompat.R.attr.colorPrimary)
        val inactive = MaterialColors.getColor(binding.pageIndicator, com.google.android.material.R.attr.colorOutlineVariant)
        for (index in 0 until binding.pageIndicator.childCount) {
            val dot = binding.pageIndicator.getChildAt(index)
            val selected = index == position
            dot.layoutParams = dot.layoutParams.apply { width = if (selected) activeWidth else size }
            dot.backgroundTintList = ColorStateList.valueOf(if (selected) active else inactive)
        }
    }
}

/** Uma página do ecrã de boas-vindas; [note] é uma frase extra opcional (ex.: aviso das notificações). */
data class OnboardingPage(
    @DrawableRes val icon: Int,
    @StringRes val title: Int,
    @StringRes val message: Int,
    @StringRes val note: Int? = null
)

private class OnboardingAdapter(private val pages: List<OnboardingPage>) :
    RecyclerView.Adapter<OnboardingAdapter.PageViewHolder>() {

    class PageViewHolder(val binding: ItemOnboardingPageBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder =
        PageViewHolder(ItemOnboardingPageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount(): Int = pages.size

    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        val page = pages[position]
        with(holder.binding) {
            pageIcon.setImageResource(page.icon)
            pageTitle.setText(page.title)
            pageMessage.setText(page.message)
            pageNote.isVisible = page.note != null
            page.note?.let { pageNote.setText(it) }
        }
    }
}
