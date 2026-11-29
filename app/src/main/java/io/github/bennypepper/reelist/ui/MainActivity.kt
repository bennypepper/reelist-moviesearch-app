package io.github.bennypepper.reelist.ui

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import io.github.bennypepper.reelist.R
import io.github.bennypepper.reelist.data.local.Movie
import io.github.bennypepper.reelist.data.local.ReelistPreferences
import io.github.bennypepper.reelist.databinding.ActivityMainBinding
import io.github.bennypepper.reelist.databinding.DialogSearchFilterBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var preferences: ReelistPreferences
    private val viewModel: MainViewModel by viewModels()

    private lateinit var searchAdapter: MovieAdapter
    private lateinit var favoritesAdapter: MovieAdapter
    private lateinit var suggestionsAdapter: ArrayAdapter<String>

    private var suggestionDebounceJob: Job? = null
    private var suppressAutocomplete = false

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
        setupToolbarActions()
        setupFloatingNavigation()
        setupStateActions()
        restoreInitialSearchText()
        observeViewModel()
    }

    private fun applyGlassEffects() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            binding.ambientBackdrop.setRenderEffect(
                RenderEffect.createBlurEffect(96f, 96f, Shader.TileMode.CLAMP)
            )
        }
    }

    private fun applyWindowInsets() {
        val initialAppBarTop = binding.appBarLayout.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(binding.appBarLayout) { view, windowInsets ->
            val bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = initialAppBarTop + bars.top)
            windowInsets
        }

        val initialDockBottomMargin =
            (binding.floatingNavDock.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin
        val initialMoviesBottomPadding = binding.rvMovies.paddingBottom
        val initialFavoritesBottomPadding = binding.rvFavorites.paddingBottom
        val initialFooterBottomPadding = binding.layoutLoadMoreFooter.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { view, windowInsets ->
            val bars = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val navBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(left = bars.left, right = bars.right)

            binding.floatingNavDock.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                bottomMargin = initialDockBottomMargin + navBars.bottom
            }
            binding.rvMovies.updatePadding(bottom = initialMoviesBottomPadding + navBars.bottom)
            binding.rvFavorites.updatePadding(bottom = initialFavoritesBottomPadding + navBars.bottom)
            binding.layoutLoadMoreFooter.updatePadding(
                bottom = initialFooterBottomPadding + navBars.bottom
            )
            windowInsets
        }
    }

    private fun setupRecyclerViews() {
        val gridLayoutManager = GridLayoutManager(this, 2)
        searchAdapter = MovieAdapter(
            isListView = false,
            onMovieClick = ::openMovieDetail,
            onFavoriteClick = { movie -> viewModel.toggleFavorite(movie) }
        )
        binding.rvMovies.layoutManager = gridLayoutManager
        binding.rvMovies.adapter = searchAdapter

        binding.rvMovies.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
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
            onFavoriteClick = { movie -> viewModel.toggleFavorite(movie) }
        )
        binding.rvFavorites.layoutManager = LinearLayoutManager(this)
        binding.rvFavorites.adapter = favoritesAdapter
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
                suppressAutocomplete = true
                binding.actvMovieTitle.setText(selected, false)
                binding.actvMovieTitle.setSelection(selected.length)
                binding.actvMovieTitle.dismissDropDown()
                binding.btnClearSearch.isVisible = true
                suppressAutocomplete = false
                hideKeyboard()
                viewModel.search(selected, recordHistory = true)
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
            suppressAutocomplete = true
            binding.actvMovieTitle.setText("", false)
            binding.actvMovieTitle.dismissDropDown()
            binding.btnClearSearch.isVisible = false
            suppressAutocomplete = false
            hideKeyboard()
            viewModel.loadTrending()
        }

        binding.btnFilter.setOnClickListener {
            showFilterDialog()
        }

        binding.btnResetFilters.setOnClickListener {
            viewModel.resetFilters()
        }
    }

    private fun setupToolbarActions() {
        updateThemeIcon(preferences.isDarkMode())

        binding.btnThemeToggle.setOnClickListener {
            val nextDarkMode = !preferences.isDarkMode()
            preferences.setDarkMode(nextDarkMode)
            updateThemeIcon(nextDarkMode)
            AppCompatDelegate.setDefaultNightMode(
                if (nextDarkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

        binding.btnApiKey.setOnClickListener {
            openApiKeyDialog()
        }

        binding.btnDemoAddKey.setOnClickListener {
            openApiKeyDialog()
        }
    }

    private fun setupFloatingNavigation() {
        binding.tabSearch.setOnClickListener {
            viewModel.selectTab(ActiveTab.SEARCH)
        }

        binding.tabFavorites.setOnClickListener {
            hideKeyboard()
            viewModel.selectTab(ActiveTab.FAVORITES)
        }
    }

    private fun updateFloatingNavigation(activeTab: ActiveTab) {
        val isSearch = activeTab == ActiveTab.SEARCH
        val activeColor = ContextCompat.getColor(this, R.color.color_blue)
        val inactiveColor = ContextCompat.getColor(this, R.color.color_text_soft)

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
            viewModel.retryLastQuery()
        }
        binding.btnSearchConfigureKey.setOnClickListener {
            openApiKeyDialog()
        }
        binding.btnLoadMore.setOnClickListener {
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
                    viewModel.favorites.collect { favorites ->
                        favoritesAdapter.submitList(favorites)
                        val isEmpty = favorites.isEmpty()
                        binding.tvNoFavorites.isVisible = isEmpty
                        binding.rvFavorites.isVisible = !isEmpty
                        binding.tvFavoritesCount.isVisible = !isEmpty
                        if (!isEmpty) {
                            binding.tvFavoritesCount.text = resources.getQuantityString(
                                R.plurals.favorites_count_badge,
                                favorites.size,
                                favorites.size
                            )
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
        binding.tvToolbarTitle.text = getString(
            if (isSearchTab) R.string.app_name else R.string.toolbar_favorites
        )
        updateFloatingNavigation(state.activeTab)

        binding.bannerDemoMode.isVisible = state.isDemoMode
        binding.viewApiKeyDemoDot.isVisible = state.isDemoMode
        binding.viewFilterBadge.isVisible = state.hasActiveFilters
        binding.btnResetFilters.isVisible = state.hasActiveFilters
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
        filterDialog.setOnShowListener { filterDialog.applyGlassBlur() }

        when (currentState.filterType) {
            "movie" -> filterBinding.rgType.check(R.id.rbMovie)
            "series" -> filterBinding.rgType.check(R.id.rbSeries)
            else -> filterBinding.rgType.check(R.id.rbAll)
        }

        filterBinding.etYear.setText(currentState.filterYear)
        filterBinding.etYear.setSelection(currentState.filterYear.length)

        filterBinding.btnResetFilter.setOnClickListener {
            filterBinding.rgType.check(R.id.rbAll)
            filterBinding.etYear.setText("")
        }

        filterBinding.btnApplyFilter.setOnClickListener {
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

    companion object {
        private const val SUGGESTION_DEBOUNCE_MS = 200L
        private const val PAGINATION_THRESHOLD = 4
    }
}

internal fun Dialog.applyGlassBlur() {
    val win = window ?: return
    win.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        win.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        win.attributes = win.attributes.apply {
            blurBehindRadius = 36
        }
    }

    val sheet = findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) ?: return
    ViewCompat.setBackgroundTintList(sheet, null)
    sheet.background = ContextCompat.getDrawable(context, R.drawable.bg_bottom_sheet)
    val radiusPx = 28f * context.resources.displayMetrics.density
    sheet.outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height + radiusPx.toInt(), radiusPx)
        }
    }
    sheet.clipToOutline = true
}
