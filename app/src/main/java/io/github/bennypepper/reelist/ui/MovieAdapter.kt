package io.github.bennypepper.reelist.ui

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import io.github.bennypepper.reelist.R
import io.github.bennypepper.reelist.data.local.Movie
import io.github.bennypepper.reelist.data.local.displayInitials
import io.github.bennypepper.reelist.data.local.displayType
import io.github.bennypepper.reelist.data.local.hasValidRating
import io.github.bennypepper.reelist.data.local.normalizedPosterUrl
import io.github.bennypepper.reelist.databinding.ItemMovieBinding
import io.github.bennypepper.reelist.databinding.ItemMovieRowBinding
import java.util.Locale

class MovieAdapter(
    private val isListView: Boolean,
    private val onMovieClick: (Movie) -> Unit,
    private val onFavoriteClick: (Movie) -> Unit
) : ListAdapter<Movie, MovieAdapter.MovieViewHolder>(MovieDiffCallback) {

    private var favoriteIds: Set<String> = emptySet()

    fun updateFavoriteIds(newFavoriteIds: Set<String>) {
        if (favoriteIds == newFavoriteIds) return
        val changedIds = (favoriteIds - newFavoriteIds) + (newFavoriteIds - favoriteIds)
        favoriteIds = newFavoriteIds
        currentList.forEachIndexed { index, movie ->
            if (movie.imdbID in changedIds) {
                notifyItemChanged(index, PAYLOAD_FAVORITE)
            }
        }
    }

    override fun getItemViewType(position: Int): Int {
        return if (isListView) VIEW_TYPE_ROW else VIEW_TYPE_CARD
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MovieViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_ROW) {
            val binding = ItemMovieRowBinding.inflate(inflater, parent, false)
            MovieViewHolder.Row(binding, onMovieClick, onFavoriteClick)
        } else {
            val binding = ItemMovieBinding.inflate(inflater, parent, false)
            MovieViewHolder.Card(binding, onMovieClick, onFavoriteClick)
        }
    }

    override fun onBindViewHolder(holder: MovieViewHolder, position: Int) {
        val movie = getItem(position)
        val isFavorite = favoriteIds.contains(movie.imdbID)
        holder.bind(movie, isFavorite)
    }

    override fun onBindViewHolder(
        holder: MovieViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.contains(PAYLOAD_FAVORITE) && holder is MovieViewHolder.Card) {
            val movie = getItem(position)
            val isFavorite = favoriteIds.contains(movie.imdbID)
            holder.bindFavorite(movie, isFavorite)
            return
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    sealed class MovieViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        abstract fun bind(movie: Movie, isFavorite: Boolean)

        class Card(
            private val binding: ItemMovieBinding,
            private val onMovieClick: (Movie) -> Unit,
            private val onFavoriteClick: (Movie) -> Unit
        ) : MovieViewHolder(binding.root) {

            override fun bind(movie: Movie, isFavorite: Boolean) {
                val context = binding.root.context
                binding.tvTitle.text = movie.title
                binding.tvYear.text = movie.year

                val typeLabel = movie.displayType()
                binding.tvCardType.isVisible = typeLabel.isNotBlank()
                binding.tvCardType.text = typeLabel

                val hasRating = movie.hasValidRating()
                binding.tvRatingSeparator.isVisible = hasRating
                binding.tvRating.isVisible = hasRating
                if (hasRating) {
                    binding.tvRating.text = context.getString(
                        R.string.card_rating_format,
                        movie.imdbRating.trim()
                    )
                }

                bindFavorite(movie, isFavorite)
                bindPoster(binding.ivPoster, binding.tvPosterInitials, movie)

                binding.btnCardHeart.setOnClickListener {
                    triggerSubtleHaptic(it)
                    onFavoriteClick(movie)
                }
                binding.root.setOnClickListener { onMovieClick(movie) }
            }

            fun bindFavorite(movie: Movie, isFavorite: Boolean) {
                val context = binding.root.context
                if (isFavorite) {
                    binding.ivCardHeart.setImageResource(R.drawable.ic_heart_filled)
                    binding.ivCardHeart.setColorFilter(
                        ContextCompat.getColor(context, R.color.color_red)
                    )
                    binding.btnCardHeart.contentDescription = context.getString(
                        R.string.cd_remove_favorite,
                        movie.title
                    )
                } else {
                    binding.ivCardHeart.setImageResource(R.drawable.ic_heart_outline)
                    binding.ivCardHeart.setColorFilter(
                        ContextCompat.getColor(context, R.color.white)
                    )
                    binding.btnCardHeart.contentDescription = context.getString(
                        R.string.cd_add_favorite,
                        movie.title
                    )
                }
            }
        }

        class Row(
            private val binding: ItemMovieRowBinding,
            private val onMovieClick: (Movie) -> Unit,
            private val onFavoriteClick: (Movie) -> Unit
        ) : MovieViewHolder(binding.root) {

            override fun bind(movie: Movie, isFavorite: Boolean) {
                val context = binding.root.context
                binding.tvTitle.text = movie.title

                val typeLabel = movie.displayType()
                    .lowercase(Locale.ROOT)
                    .replaceFirstChar { it.titlecase(Locale.ROOT) }

                binding.tvYear.text = if (movie.hasValidRating()) {
                    context.getString(
                        R.string.row_meta_three,
                        movie.year,
                        typeLabel,
                        movie.imdbRating.trim()
                    )
                } else {
                    context.getString(R.string.row_meta_two, movie.year, typeLabel)
                }

                val hasWatched = movie.isWatched
                val hasPersonalRating = movie.personalRating in 1..5
                binding.layoutRowBadges.isVisible = hasWatched || hasPersonalRating
                binding.tvRowWatchedBadge.isVisible = hasWatched
                binding.tvRowPersonalRating.isVisible = hasPersonalRating
                if (hasPersonalRating) {
                    binding.tvRowPersonalRating.text = context.getString(
                        R.string.badge_personal_rating,
                        movie.personalRating
                    )
                }

                binding.btnRemove.contentDescription = context.getString(
                    R.string.cd_remove_favorite,
                    movie.title
                )
                binding.btnRemove.setOnClickListener {
                    triggerSubtleHaptic(it)
                    onFavoriteClick(movie)
                }
                binding.root.setOnClickListener { onMovieClick(movie) }

                bindPoster(binding.ivPoster, binding.tvPosterInitials, movie)
            }
        }
    }

    private object MovieDiffCallback : DiffUtil.ItemCallback<Movie>() {
        override fun areItemsTheSame(oldItem: Movie, newItem: Movie): Boolean {
            return oldItem.imdbID == newItem.imdbID
        }

        override fun areContentsTheSame(oldItem: Movie, newItem: Movie): Boolean {
            return oldItem == newItem
        }

        override fun getChangePayload(oldItem: Movie, newItem: Movie): Any? {
            return if (oldItem.copy(isFavorite = newItem.isFavorite) == newItem) {
                PAYLOAD_FAVORITE
            } else {
                null
            }
        }
    }

    companion object {
        private const val VIEW_TYPE_CARD = 0
        private const val VIEW_TYPE_ROW = 1
        private const val PAYLOAD_FAVORITE = "payload_favorite"

        private val POSTER_GRADIENTS = arrayOf(
            intArrayOf(0xFF1E1B4B.toInt(), 0xFF2563EB.toInt(), 0xFF06B6D4.toInt()),
            intArrayOf(0xFF4C1D95.toInt(), 0xFFC026D3.toInt(), 0xFFFB7185.toInt()),
            intArrayOf(0xFF064E3B.toInt(), 0xFF0D9488.toInt(), 0xFF38BDF8.toInt()),
            intArrayOf(0xFF7F1D1D.toInt(), 0xFFEA580C.toInt(), 0xFFF59E0B.toInt()),
            intArrayOf(0xFF312E81.toInt(), 0xFF6366F1.toInt(), 0xFFEC4899.toInt()),
            intArrayOf(0xFF0F172A.toInt(), 0xFF0284C7.toInt(), 0xFF2DD4BF.toInt())
        )

        fun placeholderColorFor(title: String): Int {
            val index = Math.floorMod(title.hashCode(), POSTER_GRADIENTS.size)
            return POSTER_GRADIENTS[index][1]
        }

        fun placeholderDrawableFor(title: String): GradientDrawable {
            val index = Math.floorMod(title.hashCode(), POSTER_GRADIENTS.size)
            return GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                POSTER_GRADIENTS[index]
            )
        }

        fun bindPoster(imageView: ImageView, initialsView: TextView, movie: Movie) {
            val fallbackDrawable = placeholderDrawableFor(movie.title)
            val initials = movie.displayInitials()
            val posterUrl = movie.normalizedPosterUrl()

            if (posterUrl == null) {
                Glide.with(imageView).clear(imageView)
                imageView.setImageDrawable(null)
                imageView.background = fallbackDrawable
                initialsView.text = initials
                initialsView.isVisible = true
                return
            }

            imageView.background = fallbackDrawable
            initialsView.text = initials
            initialsView.isVisible = true

            Glide.with(imageView)
                .load(posterUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .transition(DrawableTransitionOptions.withCrossFade())
                .listener(object : RequestListener<Drawable> {
                    override fun onLoadFailed(
                        e: GlideException?,
                        model: Any?,
                        target: Target<Drawable>,
                        isFirstResource: Boolean
                    ): Boolean {
                        imageView.background = fallbackDrawable
                        initialsView.text = initials
                        initialsView.isVisible = true
                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable,
                        model: Any,
                        target: Target<Drawable>?,
                        dataSource: DataSource,
                        isFirstResource: Boolean
                    ): Boolean {
                        imageView.background = null
                        initialsView.isVisible = false
                        return false
                    }
                })
                .into(imageView)
        }
    }
}
