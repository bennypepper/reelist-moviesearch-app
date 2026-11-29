package io.github.bennypepper.reelist.ui

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.TextViewCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar
import io.github.bennypepper.reelist.R
import io.github.bennypepper.reelist.data.local.Movie
import io.github.bennypepper.reelist.data.local.ReelistPreferences
import io.github.bennypepper.reelist.databinding.ActivityMainBinding
import io.github.bennypepper.reelist.databinding.DialogSearchFilterBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var preferences: ReelistPreferences
    private val viewModel: MainViewModel by viewModels()

    private lateinit var searchAdapter: MovieAdapter
    private lateinit var favoritesAdapter: MovieAdapter
    private lateinit var suggestionsAdapter: ArrayAdapter<String>
    private lateinit var glassChromeViews: List<GlassBlurView>

    private var suggestionDebounceJob: Job? = null
    private var suppressAutocomplete = false
    private var latestRecentSearches: List<String> = emptyList()
    private var totalFavoritesCount: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        preferences = ReelistPreferences(this)

        applyGlassEffects()
        applyWindowInsets()
        setupRecyclerViews()
        setupSearchControls()
        setupDiscoveryChips()
        setupToolbarActions()
        setupLibraryControls()
        setupFloatingNavigation()
        setupStateActions()
        restoreInitialSearchText()
        observeViewModel()
    }

    private fun applyGlassEffects() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            binding.ambientBackdrop.setRenderEffect(
                RenderEffect.createBlurEffect(88f, 88f, Shader.TileMode.CLAMP)
            )
        }

        glassChromeViews = listOf(
            binding.glassBrandPill,
            binding.btnApiKey,
            binding.btnThemeToggle,
            binding.glassSearchCapsule,
            binding.btnFilter,
            binding.bannerDemoMode,
            binding.glassSectionStatus,
            binding.glassResetFilters,
            binding.glassLibrarySegment,
            binding.btnLibrarySort,
            binding.glassFavoritesHeader,
            binding.glassFavoritesCount,
            binding.bottomNavContainer
        )

        val target = binding.blurContentRoot
        glassChromeViews.forEach { glassView ->
            glassView.bindBlurTarget(target)
        }
    }

    private fun refreshGlassChrome() {
        glassChromeViews.forEach { it.refreshBlur() }
    }

    private fun applyWindowInsets() {
        val initialTopChromePadding = binding.topChromeContainer.paddingTop
        val initialDockBottomMargin =
            (binding.bottomNavContainer.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin
        val initialMoviesBottomPadding = binding.rvMovies.paddingBottom
        val initialFavoritesBottomPadding = binding.rvFavorites.paddingBottom
        val initialFooterBottomPadding = binding.layoutLoadMoreFooter.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { view, windowInsets ->
            val safeInsets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())

            view.updatePadding(left = safeInsets.left, right = safeInsets.right)
            binding.topChromeContainer.updatePadding(top = initialTopChromePadding + systemBars.top)

            binding.bottomNavContainer.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                bottomMargin = initialDockBottomMargin + systemBars.bottom
            }
            binding.rvMovies.updatePadding(bottom = initialMoviesBottomPadding + systemBars.bottom)
            binding.rvFavorites.updatePadding(bottom = initialFavoritesBottomPadding + systemBars.bottom)
            binding.layoutLoadMoreFooter.updatePadding(
                bottom = initialFooterBottomPadding + systemBars.bottom
            )
            binding.layoutSearchState.updatePadding(
                bottom = initialMoviesBottomPadding + systemBars.bottom
            )
            binding.tvNoFavorites.updatePadding(
                bottom = initialFavoritesBottomPadding + systemBars.bottom
            )
            windowInsets
        }

        val extraTopClearance = dpToPx(6)
        binding.topChromeContainer.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            val topPadding = v.height + extraTopClearance
            if (binding.rvMovies.paddingTop != topPadding) {
                val oldTop = binding.rvMovies.paddingTop
                val wasAtTop = !binding.rvMovies.canScrollVertically(-1) ||
                    binding.rvMovies.computeVerticalScrollOffset() <= oldTop
                binding.rvMovies.updatePadding(top = topPadding)
                binding.layoutSearchState.updatePadding(top = topPadding)
                if (wasAtTop) {
                    (binding.rvMovies.layoutManager as? GridLayoutManager)
                        ?.scrollToPositionWithOffset(0, 0)
                }
            }
            if (binding.rvFavorites.paddingTop != topPadding) {
                val oldTop = binding.rvFavorites.paddingTop
                val wasAtTop = !binding.rvFavorites.canScrollVertically(-1) ||
                    binding.rvFavorites.computeVerticalScrollOffset() <= oldTop
                binding.rvFavorites.updatePadding(top = topPadding)
                binding.tvNoFavorites.updatePadding(top = topPadding)
                if (wasAtTop) {
                    (binding.rvFavorites.layoutManager as? LinearLayoutManager)
                        ?.scrollToPositionWithOffset(0, 0)
                }
            }
            refreshGlassChrome()
        }
    }

    private fun setupRecyclerViews() {
        val gridLayoutManager = GridLayoutManager(this, 2)
        searchAdapter = MovieAdapter(
            isListView = false,
            onMovieClick = ::openMovieDetail,
            onFavoriteClick = { movie ->
                triggerSubtleHaptic(binding.rvMovies)
                viewModel.toggleFavorite(movie)
            }
        )
        binding.rvMovies.layoutManager = gridLayoutManager
        binding.rvMovies.adapter = searchAdapter

        binding.rvMovies.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                refreshGlassChrome()
                if (dy <= 0) return
                val state = viewModel.uiState.value
                if (!state.canLoadMore) return
                val totalItemCount = gridLayoutManager.itemCount
                val lastVisible = gridLayoutManager.findLastVisibleItemPosition()
                if (totalItemCount > 0 && lastVisible >= totalItemCount - PAGINATION_THRESHOLD) {
                    viewModel.loadNextPage()
                }
            }
        })

        favoritesAdapter = MovieAdapter(
            isListView = true,
            onMovieClick = ::openMovieDetail,
            onFavoriteClick = { movie ->
                triggerSubtleHaptic(binding.rvFavorites)
                removeFavoriteWithUndo(movie)
            }
        )
        binding.rvFavorites.layoutManager = LinearLayoutManager(this)
        binding.rvFavorites.adapter = favoritesAdapter

        binding.rvFavorites.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                refreshGlassChrome()
            }
        })

        val swipeCallback = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return
                val removedMovie = favoritesAdapter.currentList.getOrNull(position) ?: return
                triggerSubtleHaptic(binding.rvFavorites)
                removeFavoriteWithUndo(removedMovie)
            }
        }
        ItemTouchHelper(swipeCallback).attachToRecyclerView(binding.rvFavorites)
    }

    private fun removeFavoriteWithUndo(movie: Movie) {
        viewModel.toggleFavorite(movie)
        Snackbar.make(
            binding.rootContainer,
            getString(R.string.snackbar_removed_favorite, movie.title),
            Snackbar.LENGTH_LONG
        )
            .setAnchorView(binding.bottomNavContainer)
            .setAction(R.string.action_undo) {
                triggerSubtleHaptic(binding.bottomNavContainer)
                viewModel.restoreFavorite(movie)
            }
            .show()
    }

    private fun setupSearchControls() {
        suggestionsAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            mutableListOf()
        )
        binding.actvMovieTitle.setAdapter(suggestionsAdapter)

        binding.actvMovieTitle.setOnItemClickListener { parent, _, position, _ ->
            val selected = parent.getItemAtPosition(position)?.toString()?.trim().orEmpty()
            if (selected.isNotEmpty()) {
                executeChipOrSuggestionSearch(selected)
            }
        }

        binding.actvMovieTitle.doAfterTextChanged { editable ->
            val currentText = editable?.toString().orEmpty()
            binding.btnClearSearch.isVisible = currentText.isNotEmpty()
            if (suppressAutocomplete) return@doAfterTextChanged

            suggestionDebounceJob?.cancel()
            val trimmed = currentText.trim()
            if (trimmed.isEmpty()) {
                binding.actvMovieTitle.dismissDropDown()
                return@doAfterTextChanged
            }

            suggestionDebounceJob = lifecycleScope.launch {
                delay(SUGGESTION_DEBOUNCE_MS)
                viewModel.queryHistorySuggestions(trimmed)
            }
        }

        binding.actvMovieTitle.setOnEditorActionListener { _, actionId, event ->
            val isEnter = event != null &&
                event.action == KeyEvent.ACTION_DOWN &&
                event.keyCode == KeyEvent.KEYCODE_ENTER
            if (actionId == EditorInfo.IME_ACTION_SEARCH || isEnter) {
                binding.actvMovieTitle.dismissDropDown()
                hideKeyboard()
                val query = binding.actvMovieTitle.text?.toString()?.trim().orEmpty()
                if (query.isNotEmpty()) {
                    viewModel.search(query, recordHistory = true)
                } else {
                    viewModel.loadTrending()
                }
                true
            } else {
                false
            }
        }

        binding.btnClearSearch.setOnClickListener {
            triggerSubtleHaptic(it)
            suppressAutocomplete = true
            binding.actvMovieTitle.setText("", false)
            binding.actvMovieTitle.dismissDropDown()
            binding.btnClearSearch.isVisible = false
            suppressAutocomplete = false
            hideKeyboard()
            viewModel.loadTrending()
        }

        binding.btnFilter.setOnClickListener {
            triggerSubtleHaptic(it)
            showFilterDialog()
        }

        binding.btnResetFilters.setOnClickListener {
            triggerSubtleHaptic(it)
            viewModel.resetFilters()
        }
    }

    private fun setupDiscoveryChips() {
        renderDiscoveryChips(emptyList())
    }

    private fun renderDiscoveryChips(recentQueries: List<String>) {
        latestRecentSearches = recentQueries
        val container = binding.layoutDiscoveryChips
        container.removeAllViews()

        val chipHeight = dpToPx(34)
        val chipEndMargin = dpToPx(6)
        val textColor = ContextCompat.getColor(this, R.color.color_text)
        val softTextColor = ContextCompat.getColor(this, R.color.color_text_soft)

        // Recent Search Chips (with remove × button)
        recentQueries.take(MAX_RECENT_CHIPS).forEach { query ->
            val chipRow = LinearLayout(this).apply {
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

            val label = TextView(this).apply {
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
                    executeChipOrSuggestionSearch(query)
                }
            }

            val removeIcon = ImageView(this).apply {
                setImageResource(R.drawable.ic_close)
                imageTintList = ColorStateList.valueOf(softTextColor)
                contentDescription = getString(R.string.cd_remove_recent_search, query)
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(dpToPx(24), dpToPx(24))
                setPadding(dpToPx(5), dpToPx(5), dpToPx(5), dpToPx(5))
                setOnClickListener {
                    triggerSubtleHaptic(it)
                    viewModel.deleteHistoryQuery(query)
                }
            }

            chipRow.addView(label)
            chipRow.addView(removeIcon)
            container.addView(chipRow)
        }

        // Curated Quick-Discovery Frosted Pills
        val discoveryPills = listOf(
            DiscoveryChip(getString(R.string.chip_scifi)) { executeChipOrSuggestionSearch("Sci-Fi") },
            DiscoveryChip(getString(R.string.chip_thriller)) { executeChipOrSuggestionSearch("Thriller") },
            DiscoveryChip(getString(R.string.chip_nolan)) { executeChipOrSuggestionSearch("Nolan") },
            DiscoveryChip(getString(R.string.chip_batman)) { executeChipOrSuggestionSearch("Batman") },
            DiscoveryChip(getString(R.string.chip_2024)) {
                hideKeyboard()
                viewModel.applyFilters(type = "", year = "2024")
            },
            DiscoveryChip(getString(R.string.chip_series)) {
                hideKeyboard()
                viewModel.applyFilters(type = "series", year = "")
            }
        )

        discoveryPills.forEach { pill ->
            val chip = TextView(this).apply {
                text = pill.label
                setTextColor(textColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                gravity = Gravity.CENTER
                maxLines = 1
                setBackgroundResource(R.drawable.bg_glass_chip)
                isClickable = true
                isFocusable = true
                setPadding(dpToPx(11), 0, dpToPx(11), 0)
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

    private fun executeChipOrSuggestionSearch(query: String) {
        suppressAutocomplete = true
        binding.actvMovieTitle.setText(query, false)
        binding.actvMovieTitle.setSelection(query.length)
        binding.actvMovieTitle.dismissDropDown()
        binding.btnClearSearch.isVisible = true
        suppressAutocomplete = false
        hideKeyboard()
        viewModel.search(query, recordHistory = true)
    }

    private fun setupToolbarActions() {
        updateThemeIcon(preferences.isDarkMode())

        binding.btnThemeToggle.setOnClickListener {
            triggerSubtleHaptic(it)
            val nextDarkMode = !preferences.isDarkMode()
            preferences.setDarkMode(nextDarkMode)
            updateThemeIcon(nextDarkMode)
            AppCompatDelegate.setDefaultNightMode(
                if (nextDarkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

        binding.btnApiKey.setOnClickListener {
            triggerSubtleHaptic(it)
            openApiKeyDialog()
        }

        binding.btnDemoAddKey.setOnClickListener {
            triggerSubtleHaptic(it)
            openApiKeyDialog()
        }
    }

    private fun setupLibraryControls() {
        binding.tabLibAll.setOnClickListener {
            triggerSubtleHaptic(it)
            viewModel.setLibraryFilter(LibraryFilter.ALL)
        }
        binding.tabLibWatchlist.setOnClickListener {
            triggerSubtleHaptic(it)
            viewModel.setLibraryFilter(LibraryFilter.WATCHLIST)
        }
        binding.tabLibWatched.setOnClickListener {
            triggerSubtleHaptic(it)
            viewModel.setLibraryFilter(LibraryFilter.WATCHED)
        }
        binding.btnLibrarySort.setOnClickListener { anchor ->
            triggerSubtleHaptic(anchor)
            showLibrarySortMenu(anchor)
        }
    }

    private fun showLibrarySortMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, MENU_SORT_RECENT, 0, R.string.library_sort_recent)
        popup.menu.add(0, MENU_SORT_RATING, 1, R.string.library_sort_rating)
        popup.menu.add(0, MENU_SORT_YEAR, 2, R.string.library_sort_year)
        popup.menu.add(0, MENU_SORT_TITLE, 3, R.string.library_sort_title)
        popup.setOnMenuItemClickListener { item ->
            triggerSubtleHaptic(anchor)
            when (item.itemId) {
                MENU_SORT_RECENT -> viewModel.setLibrarySort(LibrarySort.RECENT)
                MENU_SORT_RATING -> viewModel.setLibrarySort(LibrarySort.RATING)
                MENU_SORT_YEAR -> viewModel.setLibrarySort(LibrarySort.YEAR)
                MENU_SORT_TITLE -> viewModel.setLibrarySort(LibrarySort.TITLE)
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
        popup.show()
    }

    private fun updateLibraryFilterUi(filter: LibraryFilter) {
        val activeColor = ContextCompat.getColor(this, R.color.glass_nav_active)
        val inactiveColor = ContextCompat.getColor(this, R.color.glass_nav_inactive)

        val tabs = listOf(
            binding.tabLibAll to LibraryFilter.ALL,
            binding.tabLibWatchlist to LibraryFilter.WATCHLIST,
            binding.tabLibWatched to LibraryFilter.WATCHED
        )
        tabs.forEach { (view, tabFilter) ->
            val selected = filter == tabFilter
            if (selected) {
                view.setBackgroundResource(R.drawable.bg_glass_tab_indicator)
                view.setTextColor(activeColor)
            } else {
                view.background = null
                view.setTextColor(inactiveColor)
            }
        }
        binding.glassLibrarySegment.refreshBlur()
    }

    private fun updateLibrarySortUi(sort: LibrarySort) {
        binding.tvLibrarySort.text = when (sort) {
            LibrarySort.RECENT -> getString(R.string.library_sort_recent)
            LibrarySort.RATING -> getString(R.string.library_sort_rating)
            LibrarySort.YEAR -> getString(R.string.library_sort_year)
            LibrarySort.TITLE -> getString(R.string.library_sort_title)
        }
        binding.btnLibrarySort.refreshBlur()
    }

    private fun setupFloatingNavigation() {
        binding.tabSearch.setOnClickListener {
            triggerSubtleHaptic(it)
            viewModel.selectTab(ActiveTab.SEARCH)
        }

        binding.tabFavorites.setOnClickListener {
            triggerSubtleHaptic(it)
            hideKeyboard()
            viewModel.selectTab(ActiveTab.FAVORITES)
        }
    }

    private fun updateFloatingNavigation(activeTab: ActiveTab) {
        val isSearch = activeTab == ActiveTab.SEARCH
        val activeColor = ContextCompat.getColor(this, R.color.glass_nav_active)
        val inactiveColor = ContextCompat.getColor(this, R.color.glass_nav_inactive)

        binding.tabSearch.isSelected = isSearch
        binding.tabFavorites.isSelected = !isSearch

        if (isSearch) {
            binding.tabSearch.setBackgroundResource(R.drawable.bg_glass_tab_indicator)
            binding.tabFavorites.background = null
        } else {
            binding.tabSearch.background = null
            binding.tabFavorites.setBackgroundResource(R.drawable.bg_glass_tab_indicator)
        }

        binding.tvTabSearch.setTextColor(if (isSearch) activeColor else inactiveColor)
        TextViewCompat.setCompoundDrawableTintList(
            binding.tvTabSearch,
            ColorStateList.valueOf(if (isSearch) activeColor else inactiveColor)
        )

        binding.tvTabFavorites.setTextColor(if (!isSearch) activeColor else inactiveColor)
        TextViewCompat.setCompoundDrawableTintList(
            binding.tvTabFavorites,
            ColorStateList.valueOf(if (!isSearch) activeColor else inactiveColor)
        )
    }

    private fun setupStateActions() {
        binding.btnSearchRetry.setOnClickListener {
            triggerSubtleHaptic(it)
            viewModel.retryLastQuery()
        }
        binding.btnSearchConfigureKey.setOnClickListener {
            triggerSubtleHaptic(it)
            openApiKeyDialog()
        }
        binding.btnLoadMore.setOnClickListener {
            triggerSubtleHaptic(it)
            viewModel.loadNextPage()
        }
    }

    private fun restoreInitialSearchText() {
        val savedQuery = viewModel.uiState.value.displayQuery
        if (savedQuery.isNotEmpty()) {
            suppressAutocomplete = true
            binding.actvMovieTitle.setText(savedQuery, false)
            binding.actvMovieTitle.setSelection(savedQuery.length)
            binding.btnClearSearch.isVisible = true
            suppressAutocomplete = false
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect(::renderUiState)
                }

                launch {
                    viewModel.favorites.collect { allFavorites ->
                        totalFavoritesCount = allFavorites.size
                        binding.glassFavoritesCount.isVisible = totalFavoritesCount > 0
                        if (totalFavoritesCount > 0) {
                            binding.tvFavoritesCount.text = resources.getQuantityString(
                                R.plurals.favorites_count_badge,
                                totalFavoritesCount,
                                totalFavoritesCount
                            )
                        }
                        refreshGlassChrome()
                    }
                }

                launch {
                    viewModel.displayedFavorites.collect { displayed ->
                        favoritesAdapter.submitList(displayed)
                        val isEmpty = displayed.isEmpty()
                        binding.tvNoFavorites.isVisible = isEmpty
                        binding.rvFavorites.isVisible = !isEmpty
                        if (isEmpty) {
                            val isFilteredEmpty = totalFavoritesCount > 0 &&
                                viewModel.libraryFilter.value != LibraryFilter.ALL
                            binding.tvNoFavoritesTitle.setText(
                                if (isFilteredEmpty) {
                                    R.string.favorites_filter_empty_title
                                } else {
                                    R.string.favorites_empty_title
                                }
                            )
                            binding.tvNoFavoritesMessage.setText(
                                if (isFilteredEmpty) {
                                    R.string.favorites_filter_empty_message
                                } else {
                                    R.string.favorites_empty_message
                                }
                            )
                        }
                        refreshGlassChrome()
                    }
                }

                launch {
                    viewModel.libraryFilter.collect(::updateLibraryFilterUi)
                }

                launch {
                    viewModel.librarySort.collect(::updateLibrarySortUi)
                }

                launch {
                    viewModel.recentSearches.collect { recent ->
                        if (recent != latestRecentSearches) {
                            renderDiscoveryChips(recent)
                        }
                    }
                }

                launch {
                    viewModel.favoriteIds.collect { ids ->
                        searchAdapter.updateFavoriteIds(ids)
                        favoritesAdapter.updateFavoriteIds(ids)
                    }
                }

                launch {
                    viewModel.historySuggestions.collect { suggestions ->
                        suggestionsAdapter.clear()
                        suggestionsAdapter.addAll(suggestions)
                        val hasFocus = binding.actvMovieTitle.hasFocus()
                        val hasQuery = !binding.actvMovieTitle.text.isNullOrBlank()
                        if (!suppressAutocomplete && hasFocus && hasQuery && suggestions.isNotEmpty()) {
                            binding.actvMovieTitle.showDropDown()
                        }
                    }
                }

                launch {
                    viewModel.toastEvents.collect { message ->
                        Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun renderUiState(state: SearchUiState) {
        val isSearchTab = state.activeTab == ActiveTab.SEARCH
        binding.layoutSearch.isVisible = isSearchTab
        binding.layoutFavorites.isVisible = !isSearchTab
        binding.searchChromeGroup.isVisible = isSearchTab
        binding.favoritesChromeGroup.isVisible = !isSearchTab

        binding.tvToolbarTitle.text = getString(
            if (isSearchTab) R.string.app_name else R.string.toolbar_favorites
        )
        updateFloatingNavigation(state.activeTab)

        binding.bannerDemoMode.isVisible = state.isDemoMode
        binding.viewApiKeyDemoDot.isVisible = state.isDemoMode
        binding.viewFilterBadge.isVisible = state.hasActiveFilters
        binding.glassResetFilters.isVisible = state.hasActiveFilters
        binding.tvFilterStatus.text = buildSectionLabel(state)

        when {
            state.isLoading -> {
                binding.progressSearch.isVisible = true
                binding.layoutMoviesContainer.isVisible = false
                binding.layoutSearchState.isVisible = false
            }

            state.errorMessage != null && state.movies.isEmpty() -> {
                binding.progressSearch.isVisible = false
                binding.layoutMoviesContainer.isVisible = false
                binding.layoutSearchState.isVisible = true
                binding.tvSearchStateTitle.text = getString(
                    if (state.isApiKeyError) {
                        R.string.search_api_key_error_title
                    } else {
                        R.string.search_error_title
                    }
                )
                binding.tvSearchStateMessage.text = state.errorMessage
                binding.btnSearchRetry.isVisible = true
                binding.btnSearchConfigureKey.isVisible = state.isApiKeyError || state.isDemoMode
            }

            state.movies.isEmpty() -> {
                binding.progressSearch.isVisible = false
                binding.layoutMoviesContainer.isVisible = false
                binding.layoutSearchState.isVisible = true
                binding.tvSearchStateTitle.text = getString(R.string.search_empty_title)
                binding.tvSearchStateMessage.text = getString(R.string.search_empty_message)
                binding.btnSearchRetry.isVisible = false
                binding.btnSearchConfigureKey.isVisible = false
            }

            else -> {
                binding.progressSearch.isVisible = false
                binding.layoutSearchState.isVisible = false
                binding.layoutMoviesContainer.isVisible = true
                searchAdapter.submitList(state.movies)

                val showFooter = state.canLoadMore || state.isLoadingMore
                binding.layoutLoadMoreFooter.isVisible = showFooter
                binding.btnLoadMore.isVisible = state.canLoadMore && !state.isLoadingMore
                binding.progressLoadMore.isVisible = state.isLoadingMore
            }
        }

        binding.rootContainer.post { refreshGlassChrome() }
    }

    private fun buildSectionLabel(state: SearchUiState): String {
        if (state.hasActiveFilters) {
            val typePart = when (state.filterType) {
                "movie" -> getString(R.string.section_filter_type_movies)
                "series" -> getString(R.string.section_filter_type_series)
                else -> ""
            }
            val yearPart = if (state.filterYear.isNotBlank()) {
                getString(R.string.section_filter_year, state.filterYear)
            } else {
                ""
            }
            val summary = when {
                typePart.isNotEmpty() && yearPart.isNotEmpty() ->
                    getString(R.string.section_filter_join, typePart, yearPart)
                typePart.isNotEmpty() -> typePart
                else -> yearPart
            }
            return getString(R.string.section_filter_prefix, summary)
        }

        return when {
            state.isTrending -> getString(R.string.section_trending)
            state.totalResults > 0 -> getString(R.string.section_results_count, state.totalResults)
            else -> getString(R.string.section_search_results)
        }
    }

    private fun showFilterDialog() {
        val currentState = viewModel.uiState.value
        val filterDialog = BottomSheetDialog(this)
        val filterBinding = DialogSearchFilterBinding.inflate(layoutInflater)
        filterDialog.setContentView(filterBinding.root)
        filterDialog.setOnShowListener {
            filterDialog.applyGlassBlur(binding.blurContentRoot)
        }

        when (currentState.filterType) {
            "movie" -> filterBinding.rgType.check(R.id.rbMovie)
            "series" -> filterBinding.rgType.check(R.id.rbSeries)
            else -> filterBinding.rgType.check(R.id.rbAll)
        }

        filterBinding.etYear.setText(currentState.filterYear)
        filterBinding.etYear.setSelection(currentState.filterYear.length)

        filterBinding.btnResetFilter.setOnClickListener {
            triggerSubtleHaptic(it)
            filterBinding.rgType.check(R.id.rbAll)
            filterBinding.etYear.setText("")
        }

        filterBinding.btnApplyFilter.setOnClickListener {
            triggerSubtleHaptic(it)
            val selectedType = when (filterBinding.rgType.checkedRadioButtonId) {
                R.id.rbMovie -> "movie"
                R.id.rbSeries -> "series"
                else -> ""
            }
            val enteredYear = filterBinding.etYear.text?.toString()?.trim().orEmpty()
            filterDialog.dismiss()
            viewModel.applyFilters(type = selectedType, year = enteredYear)
        }

        filterDialog.show()
    }

    private fun openMovieDetail(movie: Movie) {
        if (supportFragmentManager.findFragmentByTag(MovieDetailDialog.TAG) != null) return
        MovieDetailDialog.newInstance(movie.imdbID)
            .show(supportFragmentManager, MovieDetailDialog.TAG)
    }

    private fun openApiKeyDialog() {
        if (supportFragmentManager.findFragmentByTag(ApiKeyDialog.TAG) != null) return
        ApiKeyDialog.newInstance()
            .show(supportFragmentManager, ApiKeyDialog.TAG)
    }

    private fun updateThemeIcon(isDarkMode: Boolean) {
        binding.ivThemeIcon.setImageResource(
            if (isDarkMode) R.drawable.ic_sun else R.drawable.ic_moon
        )
    }

    private fun hideKeyboard() {
        val focusedView = currentFocus ?: binding.actvMovieTitle
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(focusedView.windowToken, 0)
        focusedView.clearFocus()
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    private data class DiscoveryChip(
        val label: String,
        val onClick: () -> Unit
    )

    companion object {
        private const val SUGGESTION_DEBOUNCE_MS = 200L
        private const val PAGINATION_THRESHOLD = 4
        private const val MAX_RECENT_CHIPS = 4
        private const val MENU_SORT_RECENT = 1
        private const val MENU_SORT_RATING = 2
        private const val MENU_SORT_YEAR = 3
        private const val MENU_SORT_TITLE = 4
    }
}

internal fun triggerSubtleHaptic(view: View) {
    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
}

internal fun Dialog.applyGlassBlur(blurTarget: View? = null) {
    val win = window ?: return
    win.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
    win.setDimAmount(0.18f)

    val sheet = findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) ?: return
    ViewCompat.setBackgroundTintList(sheet, null)

    if (this is BottomSheetDialog) {
        behavior.skipCollapsed = true
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
    }

    val baseBottomPadding = (sheet.getTag(R.id.bottomNavContainer) as? Int)
        ?: sheet.paddingBottom.also { sheet.setTag(R.id.bottomNavContainer, it) }
    ViewCompat.setOnApplyWindowInsetsListener(sheet) { view, windowInsets ->
        val navBars = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars())
        view.updatePadding(bottom = baseBottomPadding + navBars.bottom)
        windowInsets
    }
    ViewCompat.requestApplyInsets(sheet)

    val glassOverlay = ContextCompat.getDrawable(context, R.drawable.bg_bottom_sheet)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        win.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        win.attributes = win.attributes.apply {
            blurBehindRadius = 56
        }
        sheet.background = glassOverlay
    } else {
        val legacyBackdrop = blurTarget?.let { target ->
            createLegacySheetBlurDrawable(target, glassOverlay)
        }
        sheet.background = legacyBackdrop ?: glassOverlay
    }

    val radiusPx = 28f * context.resources.displayMetrics.density
    sheet.outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height + radiusPx.toInt(), radiusPx)
        }
    }
    sheet.clipToOutline = true
}

/**
 * Captures a fast 8x downscaled StackBlur snapshot of [target] for Android 7-11 (API 24-30)
 * so BottomSheetDialogs get the same translucent blurred backdrop as Android 12+ FLAG_BLUR_BEHIND.
 */
private fun createLegacySheetBlurDrawable(target: View, overlay: Drawable?): Drawable? {
    if (!target.isAttachedToWindow || target.width <= 0 || target.height <= 0) return null
    val scale = 8f
    val bmpWidth = ceil(target.width / scale).toInt().coerceAtLeast(1)
    val bmpHeight = ceil(target.height / scale).toInt().coerceAtLeast(1)

    return try {
        val bitmap = createBitmap(bmpWidth, bmpHeight)
        val canvas = Canvas(bitmap)
        canvas.scale(1f / scale, 1f / scale)
        target.draw(canvas)
        StackBlur.blurBitmap(bitmap, radius = 12)
        SheetBackdropBlurDrawable(bitmap, target.width, target.height, overlay)
    } catch (_: OutOfMemoryError) {
        null
    }
}

private class SheetBackdropBlurDrawable(
    private val blurredBackdrop: Bitmap,
    private val targetWidth: Int,
    private val targetHeight: Int,
    private val overlay: Drawable?
) : Drawable() {

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val srcRect = Rect()
    private val dstRect = Rect()

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return

        if (!blurredBackdrop.isRecycled && targetWidth > 0 && targetHeight > 0) {
            val scaleY = blurredBackdrop.height.toFloat() / targetHeight.toFloat()
            val sheetHeight = b.height().coerceAtMost(targetHeight)
            val topInTarget = (targetHeight - sheetHeight).coerceAtLeast(0)

            srcRect.set(
                0,
                (topInTarget * scaleY).toInt().coerceIn(0, blurredBackdrop.height - 1),
                blurredBackdrop.width,
                blurredBackdrop.height
            )
            dstRect.set(b)
            canvas.drawBitmap(blurredBackdrop, srcRect, dstRect, bitmapPaint)
        }

        overlay?.let {
            it.bounds = b
            it.draw(canvas)
        }
    }

    override fun setAlpha(alpha: Int) {
        bitmapPaint.alpha = alpha
        overlay?.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        bitmapPaint.colorFilter = colorFilter
        overlay?.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
