package com.example.baocaocuoiky.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus

data class MyPostsState(
    val activePosts: List<Post>,
    val pendingPosts: List<Post>,
    val completedPosts: List<Post>
)

class MyPostsViewModel(
    private val postRepository: PostRepository = PostRepository()
) : ViewModel() {
    
    private val _postsState = MutableLiveData<MyPostsState>()
    val postsState: LiveData<MyPostsState> = _postsState
    
    fun loadMyPosts(userId: String) {
        val myPosts = postRepository.getPostsByOwner(userId)
        
        val active = myPosts.filter { it.postStatus == PostStatus.AVAILABLE }
        val completed = myPosts.filter { 
            it.postStatus == PostStatus.TAKEN || it.postStatus == PostStatus.EXCHANGED 
        }
        val pending = myPosts.filter {
            it.postStatus != PostStatus.AVAILABLE &&
                it.postStatus != PostStatus.TAKEN &&
                it.postStatus != PostStatus.EXCHANGED
        }
        
        _postsState.value = MyPostsState(active, pending, completed)
    }
    
    fun deletePost(postId: String, userId: String) {
        postRepository.deletePost(postId)
        loadMyPosts(userId)
    }
}
