package com.ap.pautaa.seguir

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.ap.pautaa.R
import com.ap.pautaa.pro.ProStatusChecker
import com.google.android.material.imageview.ShapeableImageView
import com.squareup.picasso.Picasso

class SeguidoresAdapter(

private val seguidoresList: MutableList<Seguidor>,
private val onSeguidorClick: (Seguidor, ShapeableImageView) -> Unit,   // ANTES: (Seguidor) -> Unit
private val onFollowClick: ((Seguidor) -> Unit)? = null,
private val showFollowButton: Boolean = false,
private val currentUserId: String? = null
) : RecyclerView.Adapter<SeguidoresAdapter.SeguidorViewHolder>(){

    inner class SeguidorViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val imgProfile: ShapeableImageView = itemView.findViewById(R.id.img_profile)
        val frameBorder: FrameLayout       = itemView.findViewById(R.id.frame_profile)
        val txtName: TextView              = itemView.findViewById(R.id.txt_name)
        val txtSpecialty: TextView         = itemView.findViewById(R.id.txt_specialty)
        val btnFollow: ImageView           = itemView.findViewById(R.id.btn_follow)
        val iconArrow: ImageView           = itemView.findViewById(R.id.icon_arrow)
        val badgeOnline: View              = itemView.findViewById(R.id.badge_online)

        fun bind(seguidor: Seguidor) {
            txtName.text = if (seguidor.name.startsWith("@")) {
                seguidor.name
            } else {
                "@${seguidor.name}"
            }

            txtSpecialty.text = seguidor.specialty.ifEmpty { "Professor" }

            if (seguidor.photoUrl.isNotEmpty()) {
                Picasso.get()
                    .load(seguidor.photoUrl)
                    .placeholder(R.drawable.ic_person)
                    .error(R.drawable.ic_person)
                    .into(imgProfile)
            } else {
                imgProfile.setImageResource(R.drawable.ic_person)
            }

            // Border PRO no FrameLayout
            if (ProStatusChecker.isLoaded) {
                frameBorder.setBackgroundResource(
                    if (ProStatusChecker.isPro(seguidor.id)) R.drawable.border_gradient
                    else R.drawable.profile_border
                )
            } else {
                ProStatusChecker.isPro(seguidor.id) { isPro ->
                    itemView.post {
                        frameBorder.setBackgroundResource(
                            if (isPro) R.drawable.border_gradient
                            else R.drawable.profile_border
                        )
                    }
                }
            }

            bindFollowButton(seguidor)
            itemView.setOnClickListener { onSeguidorClick(seguidor, imgProfile) }   // ANTES: onSeguidorClick(seguidor)
        }

        private fun bindFollowButton(seguidor: Seguidor) {
            val isNotCurrentUser       = seguidor.id != currentUserId
            val shouldShowFollowButton = showFollowButton && isNotCurrentUser

            badgeOnline.visibility = if (seguidor.isOnline) View.VISIBLE else View.GONE

            when {
                !shouldShowFollowButton -> {
                    btnFollow.visibility = View.GONE
                    iconArrow.visibility = View.VISIBLE
                    btnFollow.setOnClickListener(null)
                }
                seguidor.isFollowing -> {
                    btnFollow.visibility = View.GONE
                    iconArrow.visibility = View.VISIBLE
                    btnFollow.setOnClickListener(null)
                }
                else -> {
                    btnFollow.visibility = View.VISIBLE
                    iconArrow.visibility = View.GONE
                    btnFollow.setBackgroundResource(R.drawable.bg_follow)
                    btnFollow.setImageResource(R.drawable.ic_person_add)
                    btnFollow.imageTintList = null
                    btnFollow.setOnClickListener(null)
                    btnFollow.setOnClickListener { onFollowClick?.invoke(seguidor) }
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SeguidorViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_seguidor, parent, false)
        return SeguidorViewHolder(view)
    }

    override fun onBindViewHolder(holder: SeguidorViewHolder, position: Int) {
        holder.bind(seguidoresList[position])
    }

    override fun getItemCount(): Int = seguidoresList.size

    fun updateData(newList: List<Seguidor>) {
        val diffCallback = SeguidoresDiffCallback(seguidoresList, newList)
        val diffResult   = DiffUtil.calculateDiff(diffCallback)
        seguidoresList.clear()
        seguidoresList.addAll(newList)
        diffResult.dispatchUpdatesTo(this)
    }

    fun updateItem(seguidor: Seguidor) {
        val index = seguidoresList.indexOfFirst { it.id == seguidor.id }
        if (index != -1) {
            seguidoresList[index] = seguidor
            notifyItemChanged(index)
        }
    }

    fun updateOnlineStatus(userId: String, isOnline: Boolean) {
        val index = seguidoresList.indexOfFirst { it.id == userId }
        if (index != -1) {
            seguidoresList[index].isOnline = isOnline
            notifyItemChanged(index)
        }
    }

    fun updateFollowStatus(userId: String, isFollowing: Boolean) {
        val index = seguidoresList.indexOfFirst { it.id == userId }
        if (index != -1) {
            seguidoresList[index].isFollowing = isFollowing
            notifyItemChanged(index)
        }
    }
}

class SeguidoresDiffCallback(
    private val oldList: List<Seguidor>,
    private val newList: List<Seguidor>
) : DiffUtil.Callback() {
    override fun getOldListSize() = oldList.size
    override fun getNewListSize() = newList.size
    override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int) =
        oldList[oldItemPosition].id == newList[newItemPosition].id
    override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
        val old = oldList[oldItemPosition]
        val new = newList[newItemPosition]
        return old == new &&
                old.isOnline    == new.isOnline &&
                old.isFollowing == new.isFollowing
    }
}