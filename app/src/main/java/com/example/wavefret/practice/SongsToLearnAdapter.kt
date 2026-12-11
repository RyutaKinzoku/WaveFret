package com.example.wavefret.practice

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.wavefret.R
import com.example.wavefret.practice.songsearch.LearningStage
import com.example.wavefret.practice.songsearch.SongToLearn

/**
 * Lists the song path's songs in the library, under a heading for each
 * stage, below the lessons. Each song has a "Find tab" badge and opens the
 * song finder when tapped.
 *
 * Android framework glue; which songs are listed is decided by the tested
 * [com.example.wavefret.practice.progression.SongLibraryQuery].
 *
 * @property songs Songs to list, in teaching order. Type: List<SongToLearn>
 * @property stageName Heading text of a stage. Type: (LearningStage) -> String
 * @property songDetails Secondary line of a song. Type: (SongToLearn) -> String
 * @property onSongChosen Called when a song is tapped. Type: (SongToLearn) -> Unit
 */
class SongsToLearnAdapter(
    songs: List<SongToLearn>,
    private val stageName: (LearningStage) -> String,
    private val songDetails: (SongToLearn) -> String,
    private val onSongChosen: (SongToLearn) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    /** Stage headings and songs in display order. Type: List<Any> */
    private val rows: List<Any> = songs.groupBy { it.stage }.flatMap { (stage, stageSongs) -> listOf<Any>(stage) + stageSongs }

    /**
     * @param position Row index. Type: Int
     * @return Whether the row is a stage heading or a song. Type: Int
     */
    override fun getItemViewType(position: Int): Int = if (rows[position] is LearningStage) STAGE_ROW else SONG_ROW

    /**
     * @param parent ViewGroup the row will be attached to. Type: ViewGroup
     * @param viewType Stage heading or song. Type: Int
     * @return A holder for a new row. Type: RecyclerView.ViewHolder
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val layout = if (viewType == STAGE_ROW) R.layout.item_song_to_learn_stage else R.layout.item_library_song_to_learn
        val rowView = LayoutInflater.from(parent.context).inflate(layout, parent, false)
        return object : RecyclerView.ViewHolder(rowView) {}
    }

    /**
     * @param holder Row to fill. Type: RecyclerView.ViewHolder
     * @param position Row index. Type: Int
     * @return Unit
     */
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is LearningStage -> (holder.itemView as TextView).text = stageName(row)
            is SongToLearn -> bindSong(holder.itemView, row)
        }
    }

    /** @return Number of rows. Type: Int */
    override fun getItemCount(): Int = rows.size

    /**
     * @param rowView A song row. Type: View
     * @param song The song. Type: SongToLearn
     * @return Unit
     */
    private fun bindSong(rowView: View, song: SongToLearn) {
        rowView.findViewById<TextView>(R.id.librarySongToLearnTitle).text = song.title
        rowView.findViewById<TextView>(R.id.librarySongToLearnDetails).text = songDetails(song)
        rowView.contentDescription = rowView.context.getString(R.string.song_library_find_song_description, song.title)
        rowView.setOnClickListener { onSongChosen(song) }
    }

    private companion object {
        const val STAGE_ROW = 0
        const val SONG_ROW = 1
    }
}
