package io.github.bennypepper.reelist.ui

import android.app.Dialog
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import io.github.bennypepper.reelist.R
import io.github.bennypepper.reelist.data.local.Movie
import io.github.bennypepper.reelist.data.local.hasCompleteDetails
import io.github.bennypepper.reelist.data.local.hasValidRating
import io.github.bennypepper.reelist.databinding.DialogMovieDetailBinding
import kotlinx.coroutines.launch

class MovieDetailDialog : BottomSheetDialogFragment() {

    private var _binding: DialogMovieDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()

    private var imdbID: String = ""
    private var currentMovie: Movie? = null
    private var isCurrentlyFavorite: Boolean = false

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

        binding.btnAddToFavorite.setOnClickListener {
            currentMovie?.let { movie ->
                viewModel.toggleFavorite(movie)
            }
        }

        binding.btnShare.setOnClickListener {
            shareMovie()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.favoriteIds.collect { favoriteIds ->
                    val isFav = imdbID in favoriteIds
                    isCurrentlyFavorite = isFav
                    updateFavoriteButton(isFav)
                }
            }
        }

        loadMovieDetails()
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return super.onCreateDialog(savedInstanceState).apply {
            setOnShowListener { applyGlassBlur() }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.applyGlassBlur()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun loadMovieDetails() {
        if (imdbID.isBlank()) {
            dismissAllowingStateLoss()
            return
        }

        binding.tvDialogStatus.isVisible = true
        binding.tvDialogStatus.text = getString(R.string.detail_loading)
        binding.btnAddToFavorite.isEnabled = false
        binding.btnShare.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            val result = viewModel.loadMovieDetail(imdbID)
            val currentBinding = _binding ?: return@launch

            val movie = result.movie
            if (movie != null) {
                currentMovie = movie
                currentBinding.btnAddToFavorite.isEnabled = true
                currentBinding.btnShare.isEnabled = true
                renderMovie(currentBinding, movie, result)
            } else {
                currentBinding.tvDialogStatus.isVisible = true
                currentBinding.tvDialogStatus.text =
                    result.errorMessage ?: getString(R.string.search_error_title)
            }
        }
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

        val hasRating = movie.hasValidRating()
        binding.layoutDialogRating.isVisible = hasRating
        if (hasRating) {
            binding.tvDialogRating.text = getString(
                R.string.detail_rating_format,
                movie.imdbRating.trim()
            )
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
            val red = ContextCompat.getColor(context, R.color.color_red)
            val white = ContextCompat.getColor(context, R.color.white)
            button.text = getString(R.string.detail_add_favorite)
            button.icon = ContextCompat.getDrawable(context, R.drawable.ic_heart_outline)
            button.backgroundTintList = ColorStateList.valueOf(red)
            button.setTextColor(white)
            button.iconTint = ColorStateList.valueOf(white)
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
