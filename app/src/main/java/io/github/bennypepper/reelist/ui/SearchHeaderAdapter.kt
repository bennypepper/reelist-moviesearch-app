package io.github.bennypepper.reelist.ui

import android.content.res.ColorStateList
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import io.github.bennypepper.reelist.R
import io.github.bennypepper.reelist.databinding.ItemSearchHeaderBinding

data class SearchHeaderState(
    val recentSearches: List<String> = emptyList(),
    val sectionLabel: String = "",
    val hasActiveFilters: Boolean = false,
    val isDemoMode: Boolean = false
)

class SearchHeaderAdapter(
    private val onChipSearchClick: (String) -> Unit,
    private val onChipFilterClick: (type: String, year: String) -> Unit,
    private val onRemoveRecentClick: (String) -> Unit,
    private val onResetFiltersClick: () -> Unit,
    private val onDemoPillClick: () -> Unit
) : RecyclerView.Adapter<SearchHeaderAdapter.HeaderViewHolder>() {

    private var state: SearchHeaderState = SearchHeaderState()

    fun updateState(newState: SearchHeaderState) {
        if (state == newState) return
        state = newState
        notifyItemChanged(0, PAYLOAD_HEADER_UPDATE)
    }

    override fun getItemCount(): Int = 1

    override fun getItemViewType(position: Int): Int = VIEW_TYPE_HEADER

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HeaderViewHolder {
        val binding = ItemSearchHeaderBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return HeaderViewHolder(
            binding = binding,
            onChipSearchClick = onChipSearchClick,
            onChipFilterClick = onChipFilterClick,
            onRemoveRecentClick = onRemoveRecentClick,
            onResetFiltersClick = onResetFiltersClick,
            onDemoPillClick = onDemoPillClick
        )
    }

    override fun onBindViewHolder(holder: HeaderViewHolder, position: Int) {
        holder.bind(state, forceRebuildChips = true)
    }

    override fun onBindViewHolder(
        holder: HeaderViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.contains(PAYLOAD_HEADER_UPDATE)) {
            holder.bind(state, forceRebuildChips = false)
            return
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    class HeaderViewHolder(
        private val binding: ItemSearchHeaderBinding,
        private val onChipSearchClick: (String) -> Unit,
        private val onChipFilterClick: (type: String, year: String) -> Unit,
        private val onRemoveRecentClick: (String) -> Unit,
        private val onResetFiltersClick: () -> Unit,
        private val onDemoPillClick: () -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var renderedRecentSearches: List<String>? = null

        init {
            binding.btnResetFilters.setOnClickListener {
                triggerSubtleHaptic(it)
                onResetFiltersClick()
            }
            binding.btnDemoPill.setOnClickListener {
                triggerSubtleHaptic(it)
                onDemoPillClick()
            }
        }

        fun bind(state: SearchHeaderState, forceRebuildChips: Boolean) {
            val context = binding.root.context
            binding.tvFilterStatus.text = state.sectionLabel.ifBlank {
                context.getString(R.string.section_trending)
            }
            binding.btnResetFilters.isVisible = state.hasActiveFilters
            binding.btnDemoPill.isVisible = state.isDemoMode && !state.hasActiveFilters

            if (forceRebuildChips || renderedRecentSearches != state.recentSearches) {
                renderedRecentSearches = state.recentSearches
                renderDiscoveryChips(state.recentSearches)
            }
        }

        private fun renderDiscoveryChips(recentQueries: List<String>) {
            val context = binding.root.context
            val container = binding.layoutDiscoveryChips
            container.removeAllViews()

            val density = context.resources.displayMetrics.density
            fun dpToPx(dp: Int): Int = (dp * density).toInt()

            val chipHeight = dpToPx(34)
            val chipEndMargin = dpToPx(6)
            val textColor = ContextCompat.getColor(context, R.color.color_text)
            val softTextColor = ContextCompat.getColor(context, R.color.color_text_soft)

            // Recent Search Chips (with remove × button)
            recentQueries.take(MAX_RECENT_CHIPS).forEach { query ->
                val chipRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setBackgroundResource(R.drawable.bg_glass_chip_active)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        chipHeight
                    ).apply {
                        marginEnd = chipEndMargin
                    }
                    setPadding(dpToPx(12), 0, dpToPx(6), 0)
                }

                val label = TextView(context).apply {
                    text = query
                    setTextColor(textColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    isClickable = true
                    isFocusable = true
                    setPadding(0, dpToPx(6), dpToPx(4), dpToPx(6))
                    setOnClickListener {
                        triggerSubtleHaptic(it)
                        onChipSearchClick(query)
                    }
                }

                val removeIcon = ImageView(context).apply {
                    setImageResource(R.drawable.ic_close)
                    imageTintList = ColorStateList.valueOf(softTextColor)
                    contentDescription = context.getString(R.string.cd_remove_recent_search, query)
                    isClickable = true
                    isFocusable = true
                    layoutParams = LinearLayout.LayoutParams(dpToPx(24), dpToPx(24))
                    setPadding(dpToPx(5), dpToPx(5), dpToPx(5), dpToPx(5))
                    setOnClickListener {
                        triggerSubtleHaptic(it)
                        onRemoveRecentClick(query)
                    }
                }

                chipRow.addView(label)
                chipRow.addView(removeIcon)
                container.addView(chipRow)
            }

            // Curated Quick-Discovery Frosted Pills
            val discoveryPills = listOf(
                DiscoveryPill(context.getString(R.string.chip_scifi)) { onChipSearchClick("Sci-Fi") },
                DiscoveryPill(context.getString(R.string.chip_thriller)) { onChipSearchClick("Thriller") },
                DiscoveryPill(context.getString(R.string.chip_nolan)) { onChipSearchClick("Nolan") },
                DiscoveryPill(context.getString(R.string.chip_batman)) { onChipSearchClick("Batman") },
                DiscoveryPill(context.getString(R.string.chip_2024)) { onChipFilterClick("", "2024") },
                DiscoveryPill(context.getString(R.string.chip_series)) { onChipFilterClick("series", "") }
            )

            discoveryPills.forEach { pill ->
                val chip = TextView(context).apply {
                    text = pill.label
                    setTextColor(textColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setBackgroundResource(R.drawable.bg_glass_chip)
                    isClickable = true
                    isFocusable = true
                    setPadding(dpToPx(12), 0, dpToPx(12), 0)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        chipHeight
                    ).apply {
                        marginEnd = chipEndMargin
                    }
                    setOnClickListener {
                        triggerSubtleHaptic(it)
                        pill.onClick()
                    }
                }
                container.addView(chip)
            }
        }
    }

    private data class DiscoveryPill(
        val label: String,
        val onClick: () -> Unit
    )

    companion object {
        const val VIEW_TYPE_HEADER = 100
        private const val PAYLOAD_HEADER_UPDATE = "payload_header_update"
        private const val MAX_RECENT_CHIPS = 4
    }
}
