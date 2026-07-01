package com.example.searchmovie;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.squareup.picasso.Picasso;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MovieAdapter extends RecyclerView.Adapter<MovieAdapter.MovieViewHolder> {

    private List<Movie> movieList = new ArrayList<>();
    private Set<String> favoriteIds = new HashSet<>();
    private OnMovieClickListener clickListener;
    private OnFavoriteClickListener favoriteClickListener;
    private boolean isListView = false;

    public interface OnMovieClickListener {
        void onMovieClick(Movie movie);
    }

    public interface OnFavoriteClickListener {
        void onFavoriteClick(Movie movie);
    }

    public void setOnMovieClickListener(OnMovieClickListener listener) {
        this.clickListener = listener;
    }

    public void setOnFavoriteClickListener(OnFavoriteClickListener listener) {
        this.favoriteClickListener = listener;
    }

    public void setMovies(List<Movie> movies) {
        this.movieList = movies;
        notifyDataSetChanged();
    }

    public void setFavoriteIds(Set<String> favoriteIds) {
        this.favoriteIds = favoriteIds;
        notifyDataSetChanged();
    }

    public void setListView(boolean listView) {
        this.isListView = listView;
    }

    @Override
    public int getItemViewType(int position) {
        return isListView ? 1 : 0;
    }

    @NonNull
    @Override
    public MovieViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view;
        if (viewType == 1) {
            view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_movie_row, parent, false);
        } else {
            view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_movie, parent, false);
        }
        return new MovieViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MovieViewHolder holder, int position) {
        Movie currentMovie = movieList.get(position);
        holder.tvTitle.setText(currentMovie.getTitle());

        boolean isFav = favoriteIds.contains(currentMovie.getImdbID());

        // Bind common view layouts depending on style
        if (isListView) {
            // Horizontal list row binding
            String typeStr = "";
            if (currentMovie.getType() != null && !currentMovie.getType().isEmpty()) {
                String t = currentMovie.getType();
                typeStr = " • " + t.substring(0, 1).toUpperCase() + t.substring(1);
            }
            String ratingStr = "";
            if (currentMovie.getImdbRating() != null && !currentMovie.getImdbRating().equals("N/A") && !currentMovie.getImdbRating().isEmpty()) {
                ratingStr = " • ★ " + currentMovie.getImdbRating();
            }
            holder.tvYear.setText(currentMovie.getYear() + typeStr + ratingStr);

            // Remove/Trash button click handler
            if (holder.btnRemove != null) {
                holder.btnRemove.setOnClickListener(v -> {
                    if (favoriteClickListener != null) {
                        favoriteClickListener.onFavoriteClick(currentMovie);
                    }
                });
            }
        } else {
            // Card grid binding
            holder.tvYear.setText(currentMovie.getYear());

            // Bind Type Tag (Movie/Series)
            if (holder.tvCardType != null) {
                String type = currentMovie.getType();
                if (type == null || type.isEmpty()) {
                    holder.tvCardType.setVisibility(View.GONE);
                } else {
                    holder.tvCardType.setVisibility(View.VISIBLE);
                    holder.tvCardType.setText(type.substring(0, 1).toUpperCase() + type.substring(1));
                }
            }

            // Bind Rating
            if (holder.tvRating != null) {
                String rating = currentMovie.getImdbRating();
                if (rating == null || rating.equals("N/A") || rating.isEmpty()) {
                    holder.tvRating.setText("★ —");
                } else {
                    holder.tvRating.setText("★ " + rating);
                }
            }

            // Heart Icon Toggle Visual
            if (holder.ivCardHeart != null) {
                if (isFav) {
                    holder.ivCardHeart.setImageResource(R.drawable.ic_heart_filled);
                    holder.ivCardHeart.setColorFilter(holder.itemView.getContext().getResources().getColor(R.color.color_red));
                } else {
                    holder.ivCardHeart.setImageResource(R.drawable.ic_heart_outline);
                    holder.ivCardHeart.setColorFilter(holder.itemView.getContext().getResources().getColor(R.color.white));
                }
            }

            // Heart Click Action
            if (holder.btnCardHeart != null) {
                holder.btnCardHeart.setOnClickListener(v -> {
                    if (favoriteClickListener != null) {
                        favoriteClickListener.onFavoriteClick(currentMovie);
                    }
                });
            }
        }

        // Load Poster using Picasso or show placeholder initials
        boolean hasPoster = currentMovie.getPosterUrl() != null && !currentMovie.getPosterUrl().equals("N/A") && !currentMovie.getPosterUrl().isEmpty();
        if (hasPoster) {
            if (holder.tvPosterInitials != null) {
                holder.tvPosterInitials.setVisibility(View.GONE);
            }
            holder.ivPoster.setBackground(null);
            Picasso.get()
                    .load(currentMovie.getPosterUrl())
                    .placeholder(R.drawable.ic_launcher_foreground)
                    .into(holder.ivPoster);
        } else {
            // Apply a premium solid background based on title hash code
            int[] placeholderColors = {
                0xFF22345E, // Navy
                0xFF154A46, // Teal
                0xFF2A2360, // Purple
                0xFF1C4E63, // Slate
                0xFF16294F  // Blue
            };
            int colorIndex = Math.abs(currentMovie.getTitle().hashCode()) % placeholderColors.length;
            holder.ivPoster.setImageDrawable(null); // Clear previous source image
            holder.ivPoster.setBackgroundColor(placeholderColors[colorIndex]);
            
            if (holder.tvPosterInitials != null) {
                holder.tvPosterInitials.setVisibility(View.VISIBLE);
                holder.tvPosterInitials.setText(getInitials(currentMovie.getTitle()));
            }
        }

        // Make item clickable for details dialog
        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) {
                clickListener.onMovieClick(currentMovie);
            }
        });
    }

    private String getInitials(String title) {
        if (title == null || title.isEmpty()) return "";
        String[] words = title.split(" ");
        StringBuilder initials = new StringBuilder();
        for (int i = 0; i < Math.min(2, words.length); i++) {
            if (!words[i].isEmpty()) {
                initials.append(words[i].charAt(0));
            }
        }
        return initials.toString().toUpperCase();
    }

    @Override
    public int getItemCount() {
        return movieList.size();
    }

    static class MovieViewHolder extends RecyclerView.ViewHolder {
        ImageView ivPoster;
        TextView tvTitle;
        TextView tvYear;
        TextView tvCardType; // Card layout specific
        TextView tvRating;   // Card layout specific
        ImageView ivCardHeart; // Card layout specific
        View btnCardHeart;     // Card layout specific
        View btnRemove;        // Row layout specific
        TextView tvPosterInitials; // Placeholder initials text

        public MovieViewHolder(@NonNull View itemView) {
            super(itemView);
            ivPoster = itemView.findViewById(R.id.ivPoster);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvYear = itemView.findViewById(R.id.tvYear);
            tvCardType = itemView.findViewById(R.id.tvCardType);
            tvRating = itemView.findViewById(R.id.tvRating);
            ivCardHeart = itemView.findViewById(R.id.ivCardHeart);
            btnCardHeart = itemView.findViewById(R.id.btnCardHeart);
            btnRemove = itemView.findViewById(R.id.btnRemove);
            tvPosterInitials = itemView.findViewById(R.id.tvPosterInitials);
        }
    }
}