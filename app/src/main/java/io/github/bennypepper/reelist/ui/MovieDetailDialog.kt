package io.github.bennypepper.reelist.ui

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import io.github.bennypepper.reelist.R
import io.github.bennypepper.reelist.data.local.Movie
import io.github.bennypepper.reelist.data.local.hasAwards
import io.github.bennypepper.reelist.data.local.hasCompleteDetails
import io.github.bennypepper.reelist.data.local.hasMetacritic
import io.github.bennypepper.reelist.data.local.hasRottenTomatoes
import io.github.bennypepper.reelist.data.local.hasValidRating
import io.github.bennypepper.reelist.data.local.imdbWebUrl
import io.github.bennypepper.reelist.data.local.youtubeTrailerSearchUrl
import io.github.bennypepper.reelist.databinding.DialogMovieDetailBinding
import kotlinx.coroutines.launch

class MovieDetailDialog : BottomSheetDialogFragment() {

    private var _binding: DialogMovieDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()

    private var imdbID: String = ""
    private var currentMovie: Movie? = null
    private var isCurrentlyFavorite: Boolean = false
    private var isCurrentlyWatched: Boolean = false
    private var currentPersonalRating: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        imdbID = arguments?.getString(ARG_IMDB_ID).orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogMovieDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupStarButtons()

        binding.btnToggleWatched.setOnClickListener { button ->
            val movie = currentMovie ?: return@setOnClickListener
            triggerSubtleHaptic(button)
            val nextWatched = !isCurrentlyWatched
            isCurrentlyWatched = nextWatched
            currentMovie = movie.copy(isWatched = nextWatched)
            updateWatchedButton(nextWatched)
            viewModel.toggleWatched(movie)
        }

        binding.btnWatchTrailer.setOnClickListener { button ->
            val movie = currentMovie ?: return@setOnClickListener
            triggerSubtleHaptic(button)
            openExternalUrl(movie.youtubeTrailerSearchUrl())
        }

        binding.btnOpenImdb.setOnClickListener { button ->
            val movie = currentMovie ?: return@setOnClickListener
            triggerSubtleHaptic(button)
            openExternalUrl(movie.imdbWebUrl())
        }

        binding.btnAddToFavorite.setOnClickListener { button ->
            val movie = currentMovie ?: return@setOnClickListener
            triggerSubtleHaptic(button)
            viewModel.toggleFavorite(movie)
        }

        binding.btnShare.setOnClickListener { button ->
            triggerSubtleHaptic(button)
            shareMovie()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.favoriteIds.collect { favoriteIds ->
                        val isFav = imdbID in favoriteIds
                        isCurrentlyFavorite = isFav
                        updateFavoriteButton(isFav)
                    }
                }

                launch {
                    viewModel.favorites.collect { favorites ->
                        val saved = favorites.firstOrNull { it.imdbID == imdbID }
                        if (saved != null) {
                            isCurrentlyWatched = saved.isWatched
                            currentPersonalRating = saved.personalRating
                            currentMovie = currentMovie?.copy(
                                isFavorite = true,
                                isWatched = saved.isWatched,
                                personalRating = saved.personalRating,
                                savedAt = saved.savedAt
                            ) ?: saved
                            updateWatchedButton(saved.isWatched)
                            updatePersonalRatingStars(saved.personalRating)
                        }
                    }
                }
            }
        }

        loadMovieDetails()
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return super.onCreateDialog(savedInstanceState).apply {
            setOnShowListener {
                applyGlassBlur(activity?.findViewById(R.id.blurContentRoot))
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.applyGlassBlur(activity?.findViewById(R.id.blurContentRoot))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun setupStarButtons() {
        starButtons().forEachIndexed { index, button ->
            val starNumber = index + 1
            button.contentDescription = resources.getQuantityString(
                R.plurals.cd_rate_stars,
                starNumber,
                starNumber
            )
            button.setOnClickListener {
                val movie = currentMovie ?: return@setOnClickListener
                triggerSubtleHaptic(button)
                val nextRating = if (currentPersonalRating == starNumber) 0 else starNumber
                currentPersonalRating = nextRating
                if (nextRating > 0) {
                    isCurrentlyWatched = true
                    updateWatchedButton(true)
                }
                currentMovie = movie.copy(
                    personalRating = nextRating,
                    isWatched = isCurrentlyWatched
                )
                updatePersonalRatingStars(nextRating)
                viewModel.setPersonalRating(movie, nextRating)
            }
        }
    }

    private fun starButtons(): List<ImageButton> = listOf(
        binding.btnStar1,
        binding.btnStar2,
        binding.btnStar3,
        binding.btnStar4,
        binding.btnStar5
    )

    private fun loadMovieDetails() {
        if (imdbID.isBlank()) {
            dismissAllowingStateLoss()
            return
        }

        binding.tvDialogStatus.isVisible = true
        binding.tvDialogStatus.text = getString(R.string.detail_loading)
        setActionControlsEnabled(false)

        viewLifecycleOwner.lifecycleScope.launch {
            val result = viewModel.loadMovieDetail(imdbID)
            val currentBinding = _binding ?: return@launch

            val movie = result.movie
            if (movie != null) {
                currentMovie = movie
                isCurrentlyWatched = movie.isWatched
                currentPersonalRating = movie.personalRating
                setActionControlsEnabled(true)
                renderMovie(currentBinding, movie, result)
            } else {
                currentBinding.tvDialogStatus.isVisible = true
                currentBinding.tvDialogStatus.text =
                    result.errorMessage ?: getString(R.string.search_error_title)
            }
        }
    }

    private fun setActionControlsEnabled(enabled: Boolean) {
        binding.btnAddToFavorite.isEnabled = enabled
        binding.btnShare.isEnabled = enabled
        binding.btnToggleWatched.isEnabled = enabled
        binding.btnWatchTrailer.isEnabled = enabled
        binding.btnOpenImdb.isEnabled = enabled
        starButtons().forEach { it.isEnabled = enabled }
    }

    private fun renderMovie(
        binding: DialogMovieDetailBinding,
        movie: Movie,
        result: MovieDetailResult
    ) {
        binding.tvDialogTitle.text = movie.title

        val metaParts = listOf(movie.year, movie.runtime, movie.rated)
            .map { it.trim() }
            .filter { it.isValidField() }
        binding.tvDialogRuntime.isVisible = metaParts.isNotEmpty()
        binding.tvDialogRuntime.text = metaParts.joinToString(getString(R.string.card_meta_separator))

        val hasImdb = movie.hasValidRating()
        val hasRt = movie.hasRottenTomatoes()
        val hasMc = movie.hasMetacritic()
        binding.hsvScorePills.isVisible = hasImdb || hasRt || hasMc

        binding.tvDialogRating.isVisible = hasImdb
        if (hasImdb) {
            binding.tvDialogRating.text = getString(
                R.string.detail_rating_format,
                movie.imdbRating.trim()
            )
        }

        binding.tvDialogRtRating.isVisible = hasRt
        if (hasRt) {
            binding.tvDialogRtRating.text = getString(
                R.string.detail_rt_format,
                movie.rottenTomatoesRating.trim()
            )
        }

        binding.tvDialogMcRating.isVisible = hasMc
        if (hasMc) {
            val formattedMc = movie.metacriticRating.trim().substringBefore("/")
            binding.tvDialogMcRating.text = getString(R.string.detail_mc_format, formattedMc)
        }

        binding.tvDialogStatus.isVisible = true
        binding.tvDialogStatus.text = when {
            result.isDemo -> getString(R.string.detail_status_demo)
            result.isFromCache && movie.hasCompleteDetails() -> getString(R.string.detail_status_cached)
            result.isFromCache -> getString(R.string.detail_status_partial)
            else -> getString(R.string.detail_status_live)
        }

        val fallbackText = getString(R.string.detail_not_available)
        binding.tvDialogGenre.isVisible = movie.genre.isValidField()
        binding.tvDialogGenre.text = movie.genre.trim()

        val hasAwards = movie.hasAwards()
        binding.layoutDialogAwards.isVisible = hasAwards
        if (hasAwards) {
            binding.tvDialogAwards.text = movie.awards.trim()
        }

        binding.tvDialogPlot.text = movie.plot.orFallback(fallbackText)
        binding.tvDialogActors.text = movie.actors.orFallback(fallbackText)
        binding.tvDialogDirector.text = movie.director.orFallback(fallbackText)

        MovieAdapter.bindPoster(binding.ivDialogPoster, binding.tvDialogPosterInitials, movie)
        val favIds = viewModel.favoriteIds.value
        val resolvedFavorite = if (favIds.isNotEmpty()) {
            movie.imdbID in favIds
        } else {
            isCurrentlyFavorite || movie.isFavorite
        }
        updateFavoriteButton(resolvedFavorite)
        updateWatchedButton(movie.isWatched)
        updatePersonalRatingStars(movie.personalRating)
    }

    private fun updateWatchedButton(isWatched: Boolean) {
        val currentBinding = _binding ?: return
        val context = requireContext()
        val button = currentBinding.btnToggleWatched
        if (isWatched) {
            val activeBlue = ContextCompat.getColor(context, R.color.color_cta_blue)
            val white = ContextCompat.getColor(context, R.color.white)
            button.text = getString(R.string.detail_watched)
            button.backgroundTintList = ColorStateList.valueOf(activeBlue)
            button.setTextColor(white)
            button.iconTint = ColorStateList.valueOf(white)
            button.strokeColor = ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.glass_pill_specular)
            )
        } else {
            val textColor = ContextCompat.getColor(context, R.color.color_text)
            val softColor = ContextCompat.getColor(context, R.color.color_text_soft)
            val fillColor = ContextCompat.getColor(context, R.color.glass_control_fill)
            val rimColor = ContextCompat.getColor(context, R.color.glass_control_rim)
            button.text = getString(R.string.detail_mark_watched)
            button.backgroundTintList = ColorStateList.valueOf(fillColor)
            button.setTextColor(textColor)
            button.iconTint = ColorStateList.valueOf(softColor)
            button.strokeColor = ColorStateList.valueOf(rimColor)
        }
    }

    private fun updatePersonalRatingStars(rating: Int) {
        if (_binding == null) return
        val context = requireContext()
        val activeColor = ContextCompat.getColor(context, R.color.color_blue)
        val inactiveColor = ContextCompat.getColor(context, R.color.color_text_soft)

        starButtons().forEachIndexed { index, button ->
            val filled = (index + 1) <= rating
            button.setImageResource(if (filled) R.drawable.ic_star else R.drawable.ic_star_outline)
            button.imageTintList = ColorStateList.valueOf(if (filled) activeColor else inactiveColor)
        }
    }

    private fun updateFavoriteButton(isFavorite: Boolean) {
        val currentBinding = _binding ?: return
        val context = requireContext()
        val button = currentBinding.btnAddToFavorite

        if (isFavorite) {
            val red = ContextCompat.getColor(context, R.color.color_red)
            val redSoft = ContextCompat.getColor(context, R.color.color_red_soft)
            button.text = getString(R.string.detail_remove_favorite)
            button.icon = ContextCompat.getDrawable(context, R.drawable.ic_heart_filled)
            button.backgroundTintList = ColorStateList.valueOf(redSoft)
            button.setTextColor(red)
            button.iconTint = ColorStateList.valueOf(red)
        } else {
            val red = ContextCompat.getColor(context, R.color.color_cta_red)
            val white = ContextCompat.getColor(context, R.color.white)
            button.text = getString(R.string.detail_add_favorite)
            button.icon = ContextCompat.getDrawable(context, R.drawable.ic_heart_outline)
            button.backgroundTintList = ColorStateList.valueOf(red)
            button.setTextColor(white)
            button.iconTint = ColorStateList.valueOf(white)
        }
    }

    private fun openExternalUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.detail_no_browser_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareMovie() {
        val movie = currentMovie ?: return
        val shareText = if (movie.plot.isValidField()) {
            getString(
                R.string.detail_share_text_with_plot,
                movie.title,
                movie.year,
                movie.plot.trim()
            )
        } else {
            getString(
                R.string.detail_share_text_basic,
                movie.title,
                movie.year
            )
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, movie.title)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.detail_share_chooser)))
    }

    private fun String.isValidField(): Boolean {
        val trimmed = trim()
        return trimmed.isNotEmpty() && !trimmed.equals("N/A", ignoreCase = true)
    }

    private fun String.orFallback(fallback: String): String {
        return if (isValidField()) trim() else fallback
    }

    companion object {
        const val TAG = "MovieDetailDialog"
        private const val ARG_IMDB_ID = "arg_imdb_id"

        fun newInstance(imdbID: String): MovieDetailDialog {
            return MovieDetailDialog().apply {
                arguments = bundleOf(ARG_IMDB_ID to imdbID)
            }
        }
    }
}
