# Implementation Plan: Chuyển đổi CampusShare sang Kiến trúc MVVM

## Tổng quan Migration

Dự án CampusShare hiện tại sử dụng pattern MVC cơ bản với Activities/Fragments gọi trực tiếp AppDataStore singleton. Plan này chuyển đổi toàn bộ sang MVVM chuẩn với Repository pattern, ViewModel và LiveData/StateFlow.

**Nguyên tắc migration:**
- Giữ nguyên 100% UI/UX hiện tại - không thay đổi layout XML
- AppDataStore giữ nguyên là in-memory singleton
- Repository layer làm trung gian giữa ViewModel và AppDataStore
- Activities/Fragments chỉ observe LiveData và update UI
- Mọi business logic chuyển vào ViewModel

---

## PHASE 1: Setup Dependencies và Repository Layer

### ☐ 1. Thêm ViewModel dependencies vào build.gradle.kts

**Mô tả:** Thêm các thư viện lifecycle-viewmodel-ktx, livedata-ktx vào app/build.gradle.kts để hỗ trợ ViewModel và LiveData.

**Files:**
- `e:\CuoiKyAS\Code\Code\app\build.gradle.kts`

**Nội dung thay đổi:**
Thêm vào block `dependencies`:
```kotlin
// ViewModel & LiveData
implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.6.2")
implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.6.2")
implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.2")
// Activity/Fragment KTX đã có sẵn trong project
```

**Verify:** 
```bash
cd e:\CuoiKyAS\Code\Code
./gradlew build
```
Gradle sync thành công, không có lỗi dependency resolution.

---

### ☐ 2. Tạo UserRepository - Quản lý User, login, register

**Mô tả:** Tạo repository wrap các method về User từ AppDataStore. UserRepository cung cấp methods: login, register, updateUser, updatePassword, findUserByStudentIdOrEmail.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\data\repository\UserRepository.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.User

class UserRepository {
    
    fun login(email: String, password: String): User? {
        return AppDataStore.login(email, password)
    }
    
    fun register(newUser: User, password: String): Boolean {
        return AppDataStore.register(newUser, password)
    }
    
    fun updateUser(user: User) {
        AppDataStore.updateUser(user)
    }
    
    fun updatePassword(userId: String, newPassword: String): Boolean {
        return AppDataStore.updatePassword(userId, newPassword)
    }
    
    fun findUserByStudentIdOrEmail(input: String): User? {
        return AppDataStore.findUserByStudentIdOrEmail(input)
    }
    
    fun getUserById(userId: String): User? {
        return AppDataStore.registeredAccounts
            .firstOrNull { it.first.userId == userId }?.first
    }
    
    fun getAllUsers(): List<User> {
        return AppDataStore.registeredAccounts.map { it.first }
    }
}
```

**Verify:** Build project thành công, không có compilation error.

---

### ☐ 3. Tạo PostRepository - Quản lý Post CRUD, favorites

**Mô tả:** Repository wrap các operations về Post từ AppDataStore: getAllPosts, getPostById, createPost, updatePost, deletePost, toggleFavorite, getFavoritePosts, getPostsByOwner.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\data\repository\PostRepository.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus

class PostRepository {
    
    fun getAllPosts(): List<Post> {
        return AppDataStore.posts.toList()
    }
    
    fun getPostById(postId: String): Post? {
        return AppDataStore.posts.firstOrNull { it.postId == postId }
    }
    
    fun getPostsByStatus(status: String): List<Post> {
        return AppDataStore.posts.filter { it.postStatus == status }
    }
    
    fun getPostsByOwner(ownerId: String): List<Post> {
        return AppDataStore.posts.filter { it.ownerId == ownerId }
    }
    
    fun createPost(post: Post) {
        AppDataStore.posts.add(0, post)
    }
    
    fun updatePost(post: Post): Boolean {
        val index = AppDataStore.posts.indexOfFirst { it.postId == post.postId }
        return if (index != -1) {
            AppDataStore.posts[index] = post
            true
        } else false
    }
    
    fun deletePost(postId: String) {
        AppDataStore.adminDeletePost(postId)
    }
    
    fun toggleFavorite(postId: String): Boolean {
        return AppDataStore.toggleFavorite(postId)
    }
    
    fun isFavorite(postId: String): Boolean {
        return AppDataStore.favoritePostIds.contains(postId)
    }
    
    fun getFavoritePosts(): List<Post> {
        return AppDataStore.posts.filter { 
            AppDataStore.favoritePostIds.contains(it.postId) 
        }
    }
    
    fun adminToggleHidePost(postId: String): Post? {
        return AppDataStore.adminToggleHidePost(postId)
    }
    
    fun adminApprovePost(postId: String) {
        AppDataStore.adminApprovePost(postId)
    }
    
    fun getAllCategories(): List<com.example.baocaocuoiky.data.local.CategoryItem> {
        return AppDataStore.categories.toList()
    }
}
```

**Verify:** Build project thành công.

---

### ☐ 4. Tạo RequestRepository - Quản lý ExchangeRequest

**Mô tả:** Repository wrap các operations về ExchangeRequest: sendRequest, cancelRequest, acceptRequest, rejectRequest, getRequestsByRequester, getRequestsByOwner.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\data\repository\RequestRepository.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.data.repository

import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.User

class RequestRepository {
    
    fun getAllRequests(): List<ExchangeRequest> {
        return AppDataStore.requests.toList()
    }
    
    fun getRequestsByRequester(requesterId: String): List<ExchangeRequest> {
        return AppDataStore.requests.filter { it.requesterId == requesterId }
    }
    
    fun getRequestsByOwner(ownerId: String): List<ExchangeRequest> {
        return AppDataStore.requests.filter { it.ownerId == ownerId }
    }
    
    fun getRequestsByPost(postId: String): List<ExchangeRequest> {
        return AppDataStore.requests.filter { it.postId == postId }
    }
    
    fun sendRequest(post: Post, requester: User, message: String): ExchangeRequest? {
        return AppDataStore.sendRequest(post, requester, message)
    }
    
    fun cancelRequest(requestId: String) {
        AppDataStore.cancelRequest(requestId)
    }
    
    fun rejectRequest(requestId: String) {
        AppDataStore.rejectRequest(requestId)
    }
    
    fun acceptRequest(requestId: String): Boolean {
        return AppDataStore.acceptRequest(requestId)
    }
}
```

**Verify:** Build project thành công, tất cả repositories compile OK.

---

## PHASE 2: AUTH SCREENS - Highest Priority (LoginActivity, RegisterActivity)

### ☐ 5. Tạo LoginViewModel

**Mô tả:** ViewModel xử lý login logic, validation, và expose LoginResult sealed class qua LiveData. LoginActivity chỉ observe và update UI.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\auth\LoginViewModel.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.User

sealed class LoginResult {
    data class Success(val user: User) : LoginResult()
    data class Error(val message: String) : LoginResult()
    data class AccountLocked(val userName: String) : LoginResult()
}

class LoginViewModel(
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _loginResult = MutableLiveData<LoginResult>()
    val loginResult: LiveData<LoginResult> = _loginResult
    
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    fun login(email: String, password: String) {
        // Validation
        if (email.isBlank()) {
            _loginResult.value = LoginResult.Error("Vui lòng nhập email!")
            return
        }
        if (password.isBlank()) {
            _loginResult.value = LoginResult.Error("Vui lòng nhập mật khẩu!")
            return
        }
        
        _isLoading.value = true
        
        // Thực hiện login
        val user = userRepository.login(email.trim(), password)
        
        _isLoading.value = false
        
        if (user != null) {
            if (user.isLocked) {
                _loginResult.value = LoginResult.AccountLocked(user.fullName)
            } else {
                _loginResult.value = LoginResult.Success(user)
            }
        } else {
            _loginResult.value = LoginResult.Error("Email hoặc mật khẩu chưa đúng!")
        }
    }
}
```

**Verify:** Build thành công, LoginViewModel compile OK.

---

### ☐ 6. Refactor LoginActivity để sử dụng LoginViewModel

**Mô tả:** Chuyển toàn bộ login logic từ LoginActivity vào ViewModel. Activity chỉ observe loginResult LiveData và update UI tương ứng. Giữ nguyên SessionManager và ProfileLocalStore logic.

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\auth\LoginActivity.kt`

**Thay đổi:**
1. Thêm import:
```kotlin
import androidx.activity.viewModels
```

2. Thêm ViewModel property sau `binding`:
```kotlin
private val viewModel: LoginViewModel by viewModels()
```

3. Trong `onCreate()`, sau khi check `savedUser`, thêm observer:
```kotlin
// Observe login result
viewModel.loginResult.observe(this) { result ->
    when (result) {
        is LoginResult.Success -> {
            val restored = ProfileLocalStore.applySaved(this, result.user)
            AppDataStore.updateUser(restored)
            SessionManager.saveUser(this, restored)
            Toast.makeText(this, "Xin chào ${restored.fullName}!", Toast.LENGTH_SHORT).show()
            routeByRole(restored)
        }
        is LoginResult.AccountLocked -> {
            Toast.makeText(this, "Tài khoản của bạn đã bị Admin tạm khóa!", Toast.LENGTH_LONG).show()
        }
        is LoginResult.Error -> {
            Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
        }
    }
}

viewModel.isLoading.observe(this) { isLoading ->
    binding.btnLogin.isEnabled = !isLoading
}
```

4. Thay thế toàn bộ logic trong `binding.btnLogin.setOnClickListener`:
```kotlin
binding.btnLogin.setOnClickListener {
    val email = binding.edtEmail.text.toString()
    val password = binding.edtPassword.text.toString()
    viewModel.login(email, password)
}
```

**Verify:** 
- Build thành công
- Chạy app, test login với tài khoản hợp lệ (u1/123456), login thành công
- Test với sai password, hiển thị error message
- Test với tài khoản bị khóa (u_locked/123456), hiển thị "Tài khoản bị khóa"

---

### ☐ 7. Tạo RegisterViewModel

**Mô tả:** ViewModel xử lý register logic, validation rules (email @sv.ute.udn.vn, password >=6, etc), expose RegisterResult qua LiveData.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\auth\RegisterViewModel.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.User

sealed class RegisterResult {
    object Success : RegisterResult()
    data class Error(val field: String, val message: String) : RegisterResult()
}

class RegisterViewModel(
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _registerResult = MutableLiveData<RegisterResult>()
    val registerResult: LiveData<RegisterResult> = _registerResult
    
    fun register(
        fullName: String,
        studentId: String,
        email: String,
        phone: String,
        password: String,
        confirmPassword: String
    ) {
        // Validation
        if (fullName.trim().isEmpty()) {
            _registerResult.value = RegisterResult.Error("fullName", "Vui lòng nhập họ và tên")
            return
        }
        if (studentId.trim().isEmpty()) {
            _registerResult.value = RegisterResult.Error("studentId", "Vui lòng nhập mã số sinh viên")
            return
        }
        
        val emailLower = email.trim().lowercase()
        if (!emailLower.endsWith("@sv.ute.udn.vn")) {
            _registerResult.value = RegisterResult.Error("email", "Vui lòng dùng email sinh viên (@sv.ute.udn.vn)")
            return
        }
        
        if (userRepository.findUserByStudentIdOrEmail(emailLower) != null ||
            userRepository.findUserByStudentIdOrEmail(studentId.trim()) != null) {
            _registerResult.value = RegisterResult.Error("email", "Tài khoản hoặc MSSV này đã được đăng ký")
            return
        }
        
        if (phone.trim().length < 9) {
            _registerResult.value = RegisterResult.Error("phone", "Vui lòng nhập số điện thoại hợp lệ")
            return
        }
        if (password.length < 6) {
            _registerResult.value = RegisterResult.Error("password", "Mật khẩu phải từ 6 ký tự trở lên")
            return
        }
        if (password != confirmPassword) {
            _registerResult.value = RegisterResult.Error("confirmPassword", "Mật khẩu xác nhận không khớp")
            return
        }
        
        // Create user
        val prefix = if (studentId.length >= 2) studentId.take(2) else "24"
        val newUser = User(
            userId = "u_${System.currentTimeMillis()}",
            fullName = fullName.trim(),
            studentId = studentId.trim(),
            className = "${prefix}KTPM01",
            email = emailLower,
            phone = phone.trim(),
            zaloPhone = phone.trim(),
            greenPoints = 50,
            role = "STUDENT"
        )
        
        userRepository.register(newUser, password)
        _registerResult.value = RegisterResult.Success
    }
}
```

**Verify:** Build thành công.

---

### ☐ 8. Refactor RegisterActivity để sử dụng RegisterViewModel

**Mô tả:** Chuyển validation và register logic vào ViewModel, Activity chỉ observe và hiển thị error/success.

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\auth\RegisterActivity.kt`

**Thay đổi:**
1. Thêm ViewModel:
```kotlin
import androidx.activity.viewModels

private val viewModel: RegisterViewModel by viewModels()
```

2. Trong `onCreate()`, thêm observer:
```kotlin
viewModel.registerResult.observe(this) { result ->
    when (result) {
        is RegisterResult.Success -> {
            Toast.makeText(this, "Đăng ký thành công! Vui lòng đăng nhập.", Toast.LENGTH_LONG).show()
            finish()
        }
        is RegisterResult.Error -> {
            when (result.field) {
                "fullName" -> binding.edtFullName.error = result.message
                "studentId" -> binding.edtStudentId.error = result.message
                "email" -> binding.edtEmail.error = result.message
                "phone" -> binding.edtPhone.error = result.message
                "password" -> binding.edtPassword.error = result.message
                "confirmPassword" -> binding.edtConfirmPassword.error = result.message
            }
        }
    }
}
```

3. Thay toàn bộ `handleRegister()`:
```kotlin
private fun handleRegister() {
    viewModel.register(
        fullName = binding.edtFullName.text.toString(),
        studentId = binding.edtStudentId.text.toString(),
        email = binding.edtEmail.text.toString(),
        phone = binding.edtPhone.text.toString(),
        password = binding.edtPassword.text.toString(),
        confirmPassword = binding.edtConfirmPassword.text.toString()
    )
}
```

**Verify:**
- Build thành công
- Test register với email hợp lệ, thành công và chuyển về LoginActivity
- Test với email không đúng format (@sv.ute.udn.vn), hiển thị error
- Test với password mismatch, hiển thị error

---

## PHASE 3: HOME & POST MANAGEMENT - High Priority

### ☐ 9. Tạo HomeViewModel

**Mô tả:** ViewModel quản lý state của HomeFragment: danh sách posts, selectedCategory, searchQuery. Expose postsList LiveData, loading state.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\home\HomeViewModel.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import java.text.Normalizer
import java.util.Locale

class HomeViewModel(
    private val postRepository: PostRepository = PostRepository()
) : ViewModel() {
    
    private val _posts = MutableLiveData<List<Post>>()
    val posts: LiveData<List<Post>> = _posts
    
    private val _selectedCategoryId = MutableLiveData<String?>(null)
    val selectedCategoryId: LiveData<String?> = _selectedCategoryId
    
    private val _searchQuery = MutableLiveData<String>("")
    val searchQuery: LiveData<String> = _searchQuery
    
    fun selectCategory(categoryId: String?) {
        _selectedCategoryId.value = categoryId
        loadPosts()
    }
    
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        loadPosts()
    }
    
    fun loadPosts() {
        val categoryFilter = _selectedCategoryId.value
        val query = normalizeText(_searchQuery.value.orEmpty())
        
        val filtered = postRepository.getAllPosts()
            .filter { it.postStatus == PostStatus.AVAILABLE }
            .filter { categoryFilter == null || it.categoryId == categoryFilter }
            .filter {
                query.isEmpty() ||
                    normalizeText(it.title).contains(query) ||
                    normalizeText(it.description).contains(query)
            }
            .sortedByDescending { it.createdAt }
        
        _posts.value = filtered
    }
    
    private fun normalizeText(input: String): String {
        return Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase(Locale.ROOT)
    }
}
```

**Verify:** Build thành công.

---

### ☐ 10. Refactor HomeFragment để sử dụng HomeViewModel

**Mô tả:** Xóa toàn bộ filter/search logic từ Fragment, chuyển vào ViewModel. Fragment chỉ observe posts LiveData và cập nhật adapter.

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\home\HomeFragment.kt`

**Thay đổi:**
1. Thêm ViewModel:
```kotlin
import androidx.fragment.app.viewModels

private val viewModel: HomeViewModel by viewModels()
```

2. Xóa các biến `appliedQuery`, `selectedCategoryId` cũ.

3. Trong `onViewCreated()`, thêm observers:
```kotlin
viewModel.posts.observe(viewLifecycleOwner) { posts ->
    adapter.updateData(posts)
    val query = viewModel.searchQuery.value.orEmpty()
    binding.tvHomeSectionTitle.text = if (query.isEmpty()) {
        "Tin mới đăng"
    } else {
        "Kết quả tìm kiếm (${posts.size})"
    }
    binding.tvEmpty.text = if (query.isEmpty()) {
        "Chưa có món đồ nào trong danh mục này."
    } else {
        "Không tìm thấy món đồ phù hợp với \"$query\"."
    }
    binding.tvEmpty.visibility = if (posts.isEmpty()) View.VISIBLE else View.GONE
}
```

4. Thay thế `performHomeSearch()`:
```kotlin
private fun performHomeSearch() {
    val query = binding.edtHomeSearch.text?.toString()?.trim().orEmpty()
    viewModel.setSearchQuery(query)
    
    // Đóng bàn phím
    val keyboard = requireContext()
        .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    keyboard.hideSoftInputFromWindow(binding.edtHomeSearch.windowToken, 0)
    binding.edtHomeSearch.clearFocus()
}
```

5. Thay thế `selectCategory()`:
```kotlin
private fun selectCategory(catId: String?) {
    viewModel.selectCategory(catId)
    // Update UI selection indicators (giữ nguyên logic setCatActive)
    setCatActive(binding.bgCatBooks, binding.icCatBooks, binding.tvCatBooks, catId == "books")
    setCatActive(binding.bgCatTech, binding.icCatTech, binding.tvCatTech, catId == "tech")
    setCatActive(binding.bgCatDorm, binding.icCatDorm, binding.tvCatDorm, catId == "dorm")
    setCatActive(binding.bgCatPersonal, binding.icCatPersonal, binding.tvCatPersonal, catId == "study")
    setCatActive(binding.bgCatAll, binding.icCatAll, binding.tvCatAll, catId == null)
}
```

6. Xóa method `loadPosts()` cũ, thay bằng:
```kotlin
override fun onResume() {
    super.onResume()
    viewModel.loadPosts()
}
```

7. Xóa `onSaveInstanceState` vì ViewModel tự preserve state qua configuration changes.

**Verify:**
- Build thành công
- Chạy app, mở Home tab
- Test chọn category, danh sách filter đúng
- Test search, kết quả hiển thị đúng
- Rotate device, state được giữ nguyên (không reload)

---

### ☐ 11. Tạo CreatePostViewModel

**Mô tả:** ViewModel xử lý validation input và tạo Post mới. Expose createResult LiveData (Success/Error).

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\home\CreatePostViewModel.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.PostType
import com.example.baocaocuoiky.data.model.User
import java.util.UUID

sealed class CreatePostResult {
    data class Success(val greenPoints: Int) : CreatePostResult()
    data class ValidationError(val field: String, val message: String) : CreatePostResult()
}

class CreatePostViewModel(
    private val postRepository: PostRepository = PostRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _createResult = MutableLiveData<CreatePostResult>()
    val createResult: LiveData<CreatePostResult> = _createResult
    
    private val _editingPost = MutableLiveData<Post?>()
    val editingPost: LiveData<Post?> = _editingPost
    
    fun loadPost(postId: String?) {
        if (postId != null) {
            _editingPost.value = postRepository.getPostById(postId)
        }
    }
    
    fun createOrUpdatePost(
        currentUser: User,
        editingPostId: String?,
        title: String,
        location: String,
        description: String,
        categoryId: String,
        categoryName: String,
        postType: String,
        exchangeNote: String,
        conditionValue: Int,
        imageUrls: List<String>
    ) {
        // Validation
        if (title.trim().length < 3) {
            _createResult.value = CreatePostResult.ValidationError("title", "Tên món đồ phải từ 3 ký tự!")
            return
        }
        if (location.trim().isBlank()) {
            _createResult.value = CreatePostResult.ValidationError("location", "Nhập địa điểm giao nhận!")
            return
        }
        if (description.trim().length < 5) {
            _createResult.value = CreatePostResult.ValidationError("description", "Mô tả tối thiểu 5 ký tự!")
            return
        }
        if (postType == PostType.EXCHANGE && exchangeNote.trim().isBlank()) {
            _createResult.value = CreatePostResult.ValidationError("exchangeNote", "Hãy nhập món đồ bạn muốn đổi!")
            return
        }
        
        val finalImages = imageUrls.take(3).ifEmpty { 
            listOf("https://images.unsplash.com/photo-1516979187457-637abb4f9353?w=600") 
        }
        val coverImage = finalImages.first()
        
        if (editingPostId == null) {
            // Create new post
            val newPost = Post(
                postId = "p_${UUID.randomUUID().toString().take(6)}",
                ownerId = currentUser.userId,
                ownerName = currentUser.fullName,
                ownerClass = currentUser.className,
                ownerPhone = currentUser.phone,
                categoryId = categoryId,
                categoryName = categoryName,
                title = title.trim(),
                description = description.trim(),
                conditionPercent = conditionValue,
                pickupLocation = location.trim(),
                imageUrl = coverImage,
                imageUrls = finalImages,
                postType = postType,
                postStatus = PostStatus.AVAILABLE,
                exchangeNote = exchangeNote.trim()
            )
            postRepository.createPost(newPost)
            
            // Cộng điểm
            val updatedUser = currentUser.copy(greenPoints = currentUser.greenPoints + 10)
            userRepository.updateUser(updatedUser)
            
            _createResult.value = CreatePostResult.Success(updatedUser.greenPoints)
        } else {
            // Update existing post
            val existing = postRepository.getPostById(editingPostId)
            if (existing != null) {
                val updated = existing.copy(
                    categoryId = categoryId,
                    categoryName = categoryName,
                    title = title.trim(),
                    description = description.trim(),
                    conditionPercent = conditionValue,
                    pickupLocation = location.trim(),
                    imageUrl = coverImage,
                    imageUrls = finalImages,
                    postType = postType,
                    exchangeNote = exchangeNote.trim()
                )
                postRepository.updatePost(updated)
                _createResult.value = CreatePostResult.Success(currentUser.greenPoints)
            }
        }
    }
}
```

**Verify:** Build thành công.

---

### ☐ 12. Refactor CreatePostActivity để sử dụng CreatePostViewModel

**Mô tả:** Chuyển validation và create logic vào ViewModel, Activity chỉ observe kết quả.

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\home\CreatePostActivity.kt`

**Thay đổi:**
1. Thêm ViewModel:
```kotlin
import androidx.activity.viewModels

private val viewModel: CreatePostViewModel by viewModels()
```

2. Trong `onCreate()`, load editing post:
```kotlin
editingPostId = intent.getStringExtra("EXTRA_POST_ID")
viewModel.loadPost(editingPostId)

viewModel.editingPost.observe(this) { post ->
    post?.let { loadExistingPostUI(it) }
}
```

3. Thêm observer cho createResult:
```kotlin
viewModel.createResult.observe(this) { result ->
    when (result) {
        is CreatePostResult.Success -> {
            if (editingPostId == null) {
                Toast.makeText(this, "Đăng tin thành công! +10 Điểm Sống Xanh", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Đã cập nhật bài đăng!", Toast.LENGTH_SHORT).show()
            }
            // Update SessionManager with new points
            val current = SessionManager.getCurrentUser(this)
            if (current != null) {
                SessionManager.saveUser(this, current.copy(greenPoints = result.greenPoints))
            }
            finish()
        }
        is CreatePostResult.ValidationError -> {
            when (result.field) {
                "title" -> binding.edtTitle.error = result.message
                "location" -> binding.edtLocation.error = result.message
                "description" -> binding.edtDescription.error = result.message
                "exchangeNote" -> binding.edtExchangeNote.error = result.message
            }
        }
    }
}
```

4. Thay toàn bộ method `savePost()`:
```kotlin
private fun savePost() {
    val currentUser = SessionManager.getCurrentUser(this) ?: run {
        Toast.makeText(this, "Vui lòng đăng nhập để đăng tin.", Toast.LENGTH_SHORT).show()
        return
    }
    
    val (catId, catName) = when (binding.chipGroupPostCat.checkedChipId) {
        R.id.chipPostTech -> "tech" to "Thiết bị điện tử"
        R.id.chipPostDorm -> "dorm" to "Đồ dùng KTX"
        R.id.chipPostStudy -> "study" to "Đồ cá nhân"
        else -> "books" to "Giáo trình"
    }
    
    val isExchange = binding.chipGroupPostType.checkedRadioButtonId == R.id.chipPostExchange
    val postType = if (isExchange) PostType.EXCHANGE else PostType.GIVE_AWAY
    
    viewModel.createOrUpdatePost(
        currentUser = currentUser,
        editingPostId = editingPostId,
        title = binding.edtTitle.text.toString(),
        location = binding.edtLocation.text.toString(),
        description = binding.edtDescription.text.toString(),
        categoryId = catId,
        categoryName = catName,
        postType = postType,
        exchangeNote = binding.edtExchangeNote.text.toString(),
        conditionValue = conditionValue,
        imageUrls = selectedImageUris
    )
}
```

5. Rename `loadExistingPost()` thành `loadExistingPostUI()` (giữ nguyên nội dung, chỉ populate UI).

**Verify:**
- Build thành công
- Test tạo post mới, thành công và cộng +10 điểm
- Test edit post, cập nhật thành công
- Test validation (title < 3 chars), hiển thị error

---

### ☐ 13. Tạo MyPostsViewModel

**Mô tả:** ViewModel load danh sách bài đăng của user, filter theo tab (Active/Pending/Completed), expose myPosts LiveData.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\home\MyPostsViewModel.kt`

**Nội dung:**
```kotlin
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
```

**Verify:** Build thành công.

---

### ☐ 14. Refactor MyPostsActivity để sử dụng MyPostsViewModel

**Mô tả:** Chuyển load posts logic vào ViewModel, Activity chỉ observe và update adapter theo tab.

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\home\MyPostsActivity.kt`

**Thay đổi:**
1. Thêm ViewModel:
```kotlin
import androidx.activity.viewModels

private val viewModel: MyPostsViewModel by viewModels()
```

2. Trong `onCreate()`, thêm observer:
```kotlin
viewModel.postsState.observe(this) { state ->
    binding.tvTabActiveCount.text = state.activePosts.size.toString()
    binding.tvTabPendingCount.text = state.pendingPosts.size.toString()
    binding.tvTabCompletedCount.text = state.completedPosts.size.toString()
    
    val showing = when (selectedTab) {
        0 -> state.activePosts
        1 -> state.pendingPosts
        else -> state.completedPosts
    }
    
    adapter.updateData(showing)
    binding.tvEmptyMyPosts.visibility = if (showing.isEmpty()) View.VISIBLE else View.GONE
    updateTabStyles()
}
```

3. Thay method `refreshList()`:
```kotlin
private fun refreshList() {
    val uid = SessionManager.getCurrentUser(this)?.userId ?: return
    viewModel.loadMyPosts(uid)
}
```

4. Thay method `confirmDeletePost()`:
```kotlin
private fun confirmDeletePost(post: Post) {
    AlertDialog.Builder(this)
        .setTitle("Xóa bài đăng?")
        .setMessage("Bạn chắc chắn muốn xóa \"${post.title}\" không?")
        .setNegativeButton("Hủy", null)
        .setPositiveButton("Xóa") { _, _ ->
            val uid = SessionManager.getCurrentUser(this)?.userId ?: return@setPositiveButton
            viewModel.deletePost(post.postId, uid)
            Toast.makeText(this, "Đã xóa bài đăng!", Toast.LENGTH_SHORT).show()
        }
        .show()
}
```

**Verify:**
- Build thành công
- Chạy app, vào My Posts
- Test 3 tabs (Active/Pending/Completed), hiển thị đúng
- Test delete post, xóa thành công

---

## PHASE 4: POST DETAIL & REQUESTS - Medium Priority

### ☐ 15. Tạo PostDetailViewModel

**Mô tả:** ViewModel load post detail, toggle favorite, send request. Expose post LiveData, favoriteState, sendRequestResult.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\detail\PostDetailViewModel.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.ui.detail

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.User
import com.example.baocaocuoiky.data.model.ExchangeRequest

sealed class SendRequestResult {
    object Success : SendRequestResult()
    object Failed : SendRequestResult()
}

class PostDetailViewModel(
    private val postRepository: PostRepository = PostRepository(),
    private val requestRepository: RequestRepository = RequestRepository()
) : ViewModel() {
    
    private val _post = MutableLiveData<Post?>()
    val post: LiveData<Post?> = _post
    
    private val _isFavorite = MutableLiveData<Boolean>()
    val isFavorite: LiveData<Boolean> = _isFavorite
    
    private val _myRequest = MutableLiveData<ExchangeRequest?>()
    val myRequest: LiveData<ExchangeRequest?> = _myRequest
    
    private val _sendRequestResult = MutableLiveData<SendRequestResult>()
    val sendRequestResult: LiveData<SendRequestResult> = _sendRequestResult
    
    fun loadPost(postId: String, currentUserId: String) {
        val post = postRepository.getPostById(postId)
        _post.value = post
        _isFavorite.value = postRepository.isFavorite(postId)
        
        // Load user's request if exists
        _myRequest.value = requestRepository.getAllRequests()
            .firstOrNull { it.postId == postId && it.requesterId == currentUserId }
    }
    
    fun toggleFavorite(postId: String) {
        val newState = postRepository.toggleFavorite(postId)
        _isFavorite.value = newState
    }
    
    fun sendRequest(post: Post, currentUser: User, message: String) {
        val request = requestRepository.sendRequest(post, currentUser, message)
        if (request != null) {
            _sendRequestResult.value = SendRequestResult.Success
            _myRequest.value = request
            // Reload post to update request count
            _post.value = postRepository.getPostById(post.postId)
        } else {
            _sendRequestResult.value = SendRequestResult.Failed
        }
    }
    
    fun cancelRequest(requestId: String, postId: String, currentUserId: String) {
        requestRepository.cancelRequest(requestId)
        loadPost(postId, currentUserId)
    }
}
```

**Verify:** Build thành công.

---

### ☐ 16. Refactor PostDetailActivity để sử dụng PostDetailViewModel

**Mô tả:** Chuyển load post, toggle favorite, send request logic vào ViewModel. Activity chỉ observe và update UI.

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\detail\PostDetailActivity.kt`

**Thay đổi:**
1. Thêm ViewModel:
```kotlin
import androidx.activity.viewModels

private val viewModel: PostDetailViewModel by viewModels()
```

2. Trong `onCreate()`, thêm observers:
```kotlin
viewModel.post.observe(this) { post ->
    if (post == null) {
        Toast.makeText(this, "Bài đăng không còn tồn tại!", Toast.LENGTH_SHORT).show()
        finish()
    } else {
        renderPostUI(post)
    }
}

viewModel.isFavorite.observe(this) { isFavorite ->
    updateFavoriteIcon(isFavorite)
}

viewModel.myRequest.observe(this) { request ->
    val currentUser = SessionManager.getCurrentUser(this) ?: return@observe
    val post = viewModel.post.value ?: return@observe
    setupActionButtons(post, currentUser, request)
}

viewModel.sendRequestResult.observe(this) { result ->
    when (result) {
        is SendRequestResult.Success -> {
            Toast.makeText(this, "Đã gửi yêu cầu thành công!", Toast.LENGTH_SHORT).show()
        }
        is SendRequestResult.Failed -> {
            Toast.makeText(this, "Không thể gửi yêu cầu cho bài đăng này.", Toast.LENGTH_SHORT).show()
        }
    }
}
```

3. Thay method `renderPost()`:
```kotlin
private fun renderPost() {
    val currentUser = SessionManager.getCurrentUser(this) ?: return
    viewModel.loadPost(postId, currentUser.userId)
    maybeOpenFavoriteRequestDialog(viewModel.post.value, currentUser)
}
```

4. Tách method `renderPost()` cũ thành `renderPostUI(post: Post)` - chỉ update UI, không load data.

5. Thay favorite click:
```kotlin
binding.btnFavorite.setOnClickListener {
    viewModel.toggleFavorite(postId)
}
```

6. Trong `showSendRequestDialog()`, thay AppDataStore.sendRequest bằng:
```kotlin
positiveBtn.setOnClickListener {
    val msg = dialogBinding.edtRequestMessage.text.toString().trim()
    val post = viewModel.post.value ?: return@setOnClickListener
    viewModel.sendRequest(post, currentUser, msg)
    dialog.dismiss()
}
```

7. Thay cancel request logic:
```kotlin
binding.btnSecondaryAction.setOnClickListener {
    val request = viewModel.myRequest.value ?: return@setOnClickListener
    viewModel.cancelRequest(request.requestId, postId, currentUser.userId)
    Toast.makeText(this, "Đã hủy yêu cầu!", Toast.LENGTH_SHORT).show()
}
```

**Verify:**
- Build thành công
- Mở post detail, hiển thị đúng thông tin
- Test toggle favorite, icon thay đổi đúng
- Test send request, gửi thành công
- Test cancel request, hủy thành công

---

### ☐ 17. Tạo RequestsViewModel

**Mô tả:** ViewModel load sent/received requests, accept/reject/cancel requests. Expose sentRequests, receivedRequests LiveData.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\detail\RequestsViewModel.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.ui.detail

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.RequestRepository
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.ExchangeRequest
import com.example.baocaocuoiky.data.model.User

class RequestsViewModel(
    private val requestRepository: RequestRepository = RequestRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _sentRequests = MutableLiveData<List<ExchangeRequest>>()
    val sentRequests: LiveData<List<ExchangeRequest>> = _sentRequests
    
    private val _receivedRequests = MutableLiveData<List<ExchangeRequest>>()
    val receivedRequests: LiveData<List<ExchangeRequest>> = _receivedRequests
    
    private val _updatedUser = MutableLiveData<User?>()
    val updatedUser: LiveData<User?> = _updatedUser
    
    fun loadRequests(userId: String, isReceivedTab: Boolean) {
        if (isReceivedTab) {
            _receivedRequests.value = requestRepository.getRequestsByOwner(userId)
        } else {
            _sentRequests.value = requestRepository.getRequestsByRequester(userId)
        }
    }
    
    fun acceptRequest(requestId: String, userId: String) {
        val success = requestRepository.acceptRequest(requestId)
        if (success) {
            // Load updated user with new green points
            _updatedUser.value = userRepository.getUserById(userId)
            loadRequests(userId, isReceivedTab = true)
        }
    }
    
    fun rejectRequest(requestId: String, userId: String) {
        requestRepository.rejectRequest(requestId)
        loadRequests(userId, isReceivedTab = true)
    }
    
    fun cancelRequest(requestId: String, userId: String) {
        requestRepository.cancelRequest(requestId)
        loadRequests(userId, isReceivedTab = false)
    }
}
```

**Verify:** Build thành công.

---

### ☐ 18. Refactor RequestsActivity để sử dụng RequestsViewModel

**Mô tả:** Chuyển load requests, accept/reject/cancel logic vào ViewModel. Activity chỉ observe và update adapter.

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\detail\RequestsActivity.kt`

**Thay đổi:**
1. Thêm ViewModel:
```kotlin
import androidx.activity.viewModels

private val viewModel: RequestsViewModel by viewModels()
```

2. Trong `onCreate()`, thêm observers:
```kotlin
viewModel.sentRequests.observe(this) { requests ->
    if (currentTab == 0) {
        adapter.updateData(requests, false)
        binding.tvEmptyRequests.visibility = if (requests.isEmpty()) View.VISIBLE else View.GONE
    }
}

viewModel.receivedRequests.observe(this) { requests ->
    if (currentTab == 1) {
        adapter.updateData(requests, true)
        binding.tvEmptyRequests.visibility = if (requests.isEmpty()) View.VISIBLE else View.GONE
    }
}

viewModel.updatedUser.observe(this) { user ->
    user?.let { SessionManager.saveUser(this, it) }
}
```

3. Thay method `loadRequests()`:
```kotlin
private fun loadRequests(uid: String) {
    val isReceived = currentTab == 1
    viewModel.loadRequests(uid, isReceived)
}
```

4. Trong adapter initialization, thay callbacks:
```kotlin
onAccept = { req -> confirmAccept(req, uid) },
onReject = { req ->
    viewModel.rejectRequest(req.requestId, uid)
    Toast.makeText(this, "Đã từ chối yêu cầu", Toast.LENGTH_SHORT).show()
},
onCancel = { req ->
    viewModel.cancelRequest(req.requestId, uid)
    Toast.makeText(this, "Đã hủy yêu cầu", Toast.LENGTH_SHORT).show()
}
```

5. Thay method `confirmAccept()`:
```kotlin
private fun confirmAccept(req: ExchangeRequest, uid: String) {
    AlertDialog.Builder(this)
        .setTitle("Chấp nhận người nhận này?")
        .setMessage("Hệ thống sẽ chốt giao dịch cho ${req.requesterName}, tự động từ chối các yêu cầu còn lại và cộng cho bạn +20 Điểm Sống Xanh.")
        .setNegativeButton("Quay lại", null)
        .setPositiveButton("Đồng ý") { _, _ ->
            viewModel.acceptRequest(req.requestId, uid)
            Toast.makeText(this, "Đã chốt giao dịch! +20 Điểm Sống Xanh", Toast.LENGTH_LONG).show()
        }
        .show()
}
```

**Verify:**
- Build thành công
- Mở RequestsActivity, test tab "Đã gửi", hiển thị đúng
- Test tab "Nhận được", hiển thị đúng
- Test accept request, cộng +20 điểm
- Test reject/cancel, cập nhật đúng

---

## PHASE 5: PROFILE SCREENS - Low Priority

### ☐ 19. Tạo ProfileViewModel

**Mô tả:** ViewModel load current user info, logout. Expose currentUser LiveData.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\profile\ProfileViewModel.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.ui.profile

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.User

class ProfileViewModel : ViewModel() {
    
    private val _currentUser = MutableLiveData<User?>()
    val currentUser: LiveData<User?> = _currentUser
    
    fun loadCurrentUser(context: Context) {
        _currentUser.value = SessionManager.getCurrentUser(context)
    }
    
    fun logout(context: Context) {
        SessionManager.clearSession(context)
        _currentUser.value = null
    }
}
```

**Verify:** Build thành công.

---

### ☐ 20. Refactor ProfileFragment để sử dụng ProfileViewModel

**Mô tả:** Chuyển load user logic vào ViewModel, Fragment chỉ observe và update UI. Giữ nguyên ProfileLocalStore logic (avatar).

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\profile\ProfileFragment.kt`

**Thay đổi:**
1. Thêm ViewModel:
```kotlin
import androidx.fragment.app.viewModels

private val viewModel: ProfileViewModel by viewModels()
```

2. Trong `onViewCreated()`, thêm observer:
```kotlin
viewModel.currentUser.observe(viewLifecycleOwner) { user ->
    user?.let { renderUserInfoUI(it) }
}
```

3. Thay method `renderUserInfo()`:
```kotlin
override fun onResume() {
    super.onResume()
    viewModel.loadCurrentUser(requireContext())
}

private fun renderUserInfoUI(user: User) {
    binding.tvFullName.text = user.fullName
    binding.tvStudentId.text = "MSV : ${user.studentId}"
    binding.tvClassName.text = "LỚP : ${user.className}"
    binding.tvEmail.text = user.email
    binding.tvPhone.text = user.phone.ifBlank {
        user.zaloPhone.ifBlank { "Chưa cập nhật" }
    }
    renderAvatar(user.userId)
}
```

4. Thay logout logic:
```kotlin
binding.btnLogout.setOnClickListener {
    viewModel.logout(requireContext())
    startActivity(Intent(requireContext(), LoginActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    })
    requireActivity().finish()
}
```

**Verify:**
- Build thành công
- Mở Profile tab, hiển thị đúng user info
- Test logout, quay về LoginActivity

---

### ☐ 21. Tạo EditProfileViewModel

**Mô tá:** ViewModel xử lý update profile logic, validation. Expose updateResult LiveData.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\profile\EditProfileViewModel.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.ui.profile

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.local.SessionManager
import com.example.baocaocuoiky.data.model.User

sealed class UpdateProfileResult {
    object Success : UpdateProfileResult()
    data class ValidationError(val field: String, val message: String) : UpdateProfileResult()
}

class EditProfileViewModel(
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _currentUser = MutableLiveData<User?>()
    val currentUser: LiveData<User?> = _currentUser
    
    private val _updateResult = MutableLiveData<UpdateProfileResult>()
    val updateResult: LiveData<UpdateProfileResult> = _updateResult
    
    fun loadCurrentUser(context: Context) {
        _currentUser.value = SessionManager.getCurrentUser(context)
    }
    
    fun updateProfile(
        context: Context,
        name: String,
        className: String,
        contact: String
    ) {
        // Validation
        if (name.trim().length !in 2..80) {
            _updateResult.value = UpdateProfileResult.ValidationError(
                "fullName", 
                "Họ tên phải từ 2 đến 80 ký tự"
            )
            return
        }
        if (className.trim().isBlank()) {
            _updateResult.value = UpdateProfileResult.ValidationError(
                "className", 
                "Vui lòng nhập Lớp / Khoa"
            )
            return
        }
        if (contact.isNotEmpty() && !Regex("^0[0-9]{9}$").matches(contact)) {
            _updateResult.value = UpdateProfileResult.ValidationError(
                "contact", 
                "Số điện thoại gồm 10 chữ số và bắt đầu bằng 0"
            )
            return
        }
        
        val current = _currentUser.value ?: return
        val updated = current.copy(
            fullName = name.trim(),
            className = className.trim(),
            phone = contact.trim(),
            zaloPhone = contact.trim()
        )
        
        userRepository.updateUser(updated)
        SessionManager.saveUser(context, updated)
        
        _updateResult.value = UpdateProfileResult.Success
    }
}
```

**Verify:** Build thành công.

---

### ☐ 22. Refactor EditProfileActivity để sử dụng EditProfileViewModel

**Mô tả:** Chuyển validation và update logic vào ViewModel. Activity chỉ observe kết quả. Giữ nguyên ProfileLocalStore logic.

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\profile\EditProfileActivity.kt`

**Thay đổi:**
1. Thêm ViewModel:
```kotlin
import androidx.activity.viewModels

private val viewModel: EditProfileViewModel by viewModels()
```

2. Trong `onCreate()`, thay getCurrentUser logic:
```kotlin
viewModel.loadCurrentUser(this)

viewModel.currentUser.observe(this) { user ->
    if (user == null) {
        finish()
        return@observe
    }
    binding.edtFullName.setText(user.fullName)
    binding.edtClassName.setText(user.className)
    binding.edtContact.setText(user.phone.ifBlank { user.zaloPhone })
    binding.tvStudentId.text = user.studentId
    binding.tvEmail.text = user.email
    showAvatar(user.userId)
}

viewModel.updateResult.observe(this) { result ->
    when (result) {
        is UpdateProfileResult.Success -> {
            pendingAvatarUri?.let { uri ->
                val userId = viewModel.currentUser.value?.userId ?: return@observe
                ProfileLocalStore.saveAvatar(this, userId, uri)
            }
            val userId = viewModel.currentUser.value?.userId ?: return@observe
            val updated = viewModel.currentUser.value ?: return@observe
            ProfileLocalStore.saveProfile(this, updated)
            setResult(Activity.RESULT_OK)
            Toast.makeText(this, "Đã lưu thay đổi hồ sơ!", Toast.LENGTH_SHORT).show()
            finish()
        }
        is UpdateProfileResult.ValidationError -> {
            when (result.field) {
                "fullName" -> {
                    binding.edtFullName.error = result.message
                    binding.edtFullName.requestFocus()
                }
                "className" -> {
                    binding.edtClassName.error = result.message
                    binding.edtClassName.requestFocus()
                }
                "contact" -> {
                    binding.edtContact.error = result.message
                    binding.edtContact.requestFocus()
                }
            }
        }
    }
}
```

3. Thay Save button logic:
```kotlin
binding.btnSave.setOnClickListener {
    val name = binding.edtFullName.text.toString()
    val className = binding.edtClassName.text.toString()
    val contact = binding.edtContact.text.toString()
    
    viewModel.updateProfile(this, name, className, contact)
}
```

**Verify:**
- Build thành công
- Mở Edit Profile, hiển thị đúng thông tin
- Test update với valid data, lưu thành công
- Test với invalid phone, hiển thị error
- Test với name < 2 chars, hiển thị error

---

## PHASE 6: ADMIN SCREENS - Low Priority

### ☐ 23. Tạo AdminViewModel

**Mô tả:** ViewModel quản lý admin dashboard: load all users, posts, filter, approve/delete posts, lock/unlock users.

**Files:**
- TẠO MỚI: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\admin\AdminViewModel.kt`

**Nội dung:**
```kotlin
package com.example.baocaocuoiky.ui.admin

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.baocaocuoiky.data.repository.PostRepository
import com.example.baocaocuoiky.data.repository.UserRepository
import com.example.baocaocuoiky.data.model.Post
import com.example.baocaocuoiky.data.model.PostStatus
import com.example.baocaocuoiky.data.model.User

data class AdminStats(
    val totalPosts: Int,
    val pendingPosts: Int,
    val totalStudents: Int,
    val completedPosts: Int
)

class AdminViewModel(
    private val postRepository: PostRepository = PostRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {
    
    private val _posts = MutableLiveData<List<Post>>()
    val posts: LiveData<List<Post>> = _posts
    
    private val _users = MutableLiveData<List<User>>()
    val users: LiveData<List<User>> = _users
    
    private val _stats = MutableLiveData<AdminStats>()
    val stats: LiveData<AdminStats> = _stats
    
    fun loadPosts() {
        _posts.value = postRepository.getAllPosts()
        updateStats()
    }
    
    fun loadUsers() {
        val allUsers = userRepository.getAllUsers().filter { it.role != "ADMIN" }
        _users.value = allUsers
        updateStats()
    }
    
    fun filterPosts(subFilter: Int, query: String) {
        val allPosts = postRepository.getAllPosts()
        val filtered = when (subFilter) {
            0 -> allPosts.filter { it.postStatus == PostStatus.PENDING }
            1 -> allPosts
            else -> allPosts.filter { it.postStatus == PostStatus.AVAILABLE }
        }
        
        val searched = if (query.isBlank()) {
            filtered
        } else {
            filtered.filter {
                it.title.lowercase().contains(query.lowercase()) ||
                    it.ownerName.lowercase().contains(query.lowercase())
            }
        }
        
        _posts.value = searched
    }
    
    fun filterUsers(subFilter: Int, query: String) {
        val allUsers = userRepository.getAllUsers().filter { it.role != "ADMIN" }
        val filtered = when (subFilter) {
            0 -> allUsers
            1 -> allUsers.filter { !it.isLocked }
            else -> allUsers.filter { it.isLocked }
        }
        
        val searched = if (query.isBlank()) {
            filtered
        } else {
            filtered.filter {
                it.fullName.lowercase().contains(query.lowercase()) ||
                    it.studentId.lowercase().contains(query.lowercase()) ||
                    it.className.lowercase().contains(query.lowercase())
            }
        }
        
        _users.value = searched
    }
    
    fun approvePost(postId: String) {
        postRepository.adminApprovePost(postId)
        loadPosts()
    }
    
    fun deletePost(postId: String) {
        postRepository.deletePost(postId)
        loadPosts()
    }
    
    fun toggleLockUser(userId: String): Boolean {
        val user = userRepository.getUserById(userId) ?: return false
        val updated = user.copy(isLocked = !user.isLocked)
        userRepository.updateUser(updated)
        loadUsers()
        return updated.isLocked
    }
    
    private fun updateStats() {
        val allPosts = postRepository.getAllPosts()
        val students = userRepository.getAllUsers().filter { it.role != "ADMIN" }
        
        _stats.value = AdminStats(
            totalPosts = allPosts.size,
            pendingPosts = allPosts.count { it.postStatus == PostStatus.PENDING },
            totalStudents = students.size,
            completedPosts = allPosts.count { 
                it.postStatus == PostStatus.TAKEN || it.postStatus == PostStatus.EXCHANGED 
            }
        )
    }
}
```

**Verify:** Build thành công.

---

### ☐ 24. Refactor AdminDashboardActivity để sử dụng AdminViewModel

**Mô tả:** Chuyển toàn bộ load data, filter, admin actions vào ViewModel. Activity chỉ observe và update UI/adapters.

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui\admin\AdminDashboardActivity.kt`

**Thay đổi:**
1. Thêm ViewModel:
```kotlin
import androidx.activity.viewModels

private val viewModel: AdminViewModel by viewModels()
```

2. Trong `onCreate()`, thêm observers:
```kotlin
viewModel.stats.observe(this) { stats ->
    binding.tvStatTotalPosts.text = stats.totalPosts.toString()
    binding.tvStatPending.text = stats.pendingPosts.toString()
    binding.tvStatStudents.text = stats.totalStudents.toString()
    binding.tvStatCompleted.text = stats.completedPosts.toString()
}

viewModel.posts.observe(this) { posts ->
    if (mainTab == 0) {
        postAdapter.updateData(posts)
        binding.tvAdminEmpty.visibility = if (posts.isEmpty()) View.VISIBLE else View.GONE
    }
}

viewModel.users.observe(this) { users ->
    if (mainTab == 1) {
        userAdapter.updateData(users)
        binding.tvAdminEmpty.visibility = if (users.isEmpty()) View.VISIBLE else View.GONE
    }
}
```

3. Thay method `refreshUI()`:
```kotlin
private fun refreshUI() {
    val query = binding.edtAdminSearch.text.toString().trim()
    
    if (mainTab == 0) {
        viewModel.filterPosts(subFilter, query)
    } else {
        viewModel.filterUsers(subFilter, query)
    }
    
    stylePill(binding.pillFilter1, subFilter == 0)
    stylePill(binding.pillFilter2, subFilter == 1)
    stylePill(binding.pillFilter3, subFilter == 2)
}
```

4. Thay method `switchMainTab()`:
```kotlin
private fun switchMainTab(tab: Int) {
    mainTab = tab
    subFilter = 0
    binding.edtAdminSearch.setText("")
    
    // Update UI styles (giữ nguyên)
    // ...
    
    if (tab == 0) {
        viewModel.loadPosts()
        binding.rvAdminList.adapter = postAdapter
    } else {
        viewModel.loadUsers()
        binding.rvAdminList.adapter = userAdapter
    }
}
```

5. Trong postAdapter initialization, thay callbacks:
```kotlin
onApprove = { post ->
    viewModel.approvePost(post.postId)
    Toast.makeText(this, "Đã duyệt bài \"${post.title}\"", Toast.LENGTH_SHORT).show()
},
onDelete = { post -> showRejectDialog(post) }
```

6. Trong userAdapter initialization:
```kotlin
userAdapter = AdminUserAdapter(emptyList()) { user ->
    val lockedNow = viewModel.toggleLockUser(user.userId)
    val msg = if (lockedNow) "Đã khóa tài khoản ${user.fullName}" else "Đã mở khóa ${user.fullName}"
    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
```

7. Trong `showRejectDialog()`, thay AppDataStore.adminDeletePost:
```kotlin
dialogBinding.btnConfirmReject.setOnClickListener {
    // ... (validation logic giữ nguyên)
    viewModel.deletePost(post.postId)
    Toast.makeText(this, "Đã gỡ bài: $finalReason", Toast.LENGTH_LONG).show()
    dialog.dismiss()
}
```

**Verify:**
- Build thành công
- Login với admin (admin@ute.udn.vn / admin123)
- Test tab Posts, filter các tab (Chờ duyệt/Tất cả/Đang hiển thị)
- Test approve post, post chuyển sang Available
- Test delete post, xóa thành công
- Test tab Users, filter (Tất cả/Hoạt động/Đã khóa)
- Test lock/unlock user, status thay đổi

---

## PHASE 7: VERIFICATION & CLEANUP

### ☐ 25. Final verification - Build và test toàn bộ app

**Mô tả:** Build project, chạy full flow từ login → tạo post → request → admin. Verify không còn direct calls tới AppDataStore từ UI layer.

**Verification steps:**

1. **Build project:**
```bash
cd e:\CuoiKyAS\Code\Code
./gradlew clean build
```
Build thành công, không có warning/error.

2. **Test Auth flow:**
- Login với u1/123456 → Success, vào MainActivity
- Logout → quay về LoginActivity
- Register tài khoản mới → Success
- Login với tài khoản mới → Success

3. **Test Home & Posts:**
- Mở Home tab, hiển thị danh sách posts
- Chọn category → filter đúng
- Search "giáo trình" → hiển thị kết quả
- Rotate device → state giữ nguyên
- Create new post → +10 điểm, hiển thị trong My Posts

4. **Test Post Detail & Requests:**
- Mở post detail → hiển thị đúng
- Toggle favorite → icon thay đổi
- Send request → gửi thành công
- Cancel request → hủy thành công
- Mở RequestsActivity → tab "Đã gửi" và "Nhận được" hiển thị đúng

5. **Test Profile:**
- Mở Profile tab → hiển thị user info
- Edit profile → update thành công
- Verify điểm Sống Xanh cập nhật sau create post

6. **Test Admin:**
- Login admin → vào AdminDashboard
- Duyệt bài pending → chuyển Available
- Khóa user → user bị lock
- Mở khóa → user active lại

7. **Code inspection:**
Grep check không còn direct AppDataStore calls từ UI:
```bash
cd e:\CuoiKyAS\Code\Code\app\src\main\java\com\example\baocaocuoiky\ui
grep -r "AppDataStore\." . --include="*.kt" | grep -v "import"
```
Kết quả: 0 matches (ngoại trừ imports).

**Expected result:** Tất cả test cases pass, không có regression, app hoạt động như cũ nhưng với MVVM architecture.

---

## PHASE 8: DOCUMENTATION

### ☐ 26. Cập nhật README.md với architecture mới

**Mô tả:** Cập nhật README.md, thêm section giải thích MVVM architecture, cấu trúc Repository/ViewModel.

**Files:**
- SỬA: `e:\CuoiKyAS\Code\Code\README.md`

**Thêm section:**
```markdown
## Kiến trúc MVVM

Dự án sử dụng kiến trúc MVVM (Model-View-ViewModel) chuẩn:

### Layers:

1. **Model** (`data/model/`): Data classes (User, Post, ExchangeRequest)
2. **Repository** (`data/repository/`): 
   - UserRepository: Quản lý User operations
   - PostRepository: Quản lý Post CRUD, favorites
   - RequestRepository: Quản lý ExchangeRequest
3. **ViewModel** (`ui/*/ViewModel.kt`): 
   - Xử lý business logic
   - Expose LiveData/StateFlow cho View
   - Không phụ thuộc Android UI framework
4. **View** (`ui/`): Activities/Fragments
   - Observe ViewModel LiveData
   - Chỉ xử lý UI rendering
   - Không gọi trực tiếp AppDataStore

### Data Flow:
```
User Action → View → ViewModel → Repository → AppDataStore
                ↑        ↓
              LiveData observe
```

### Dependencies:
- `lifecycle-viewmodel-ktx:2.6.2`: ViewModel support
- `lifecycle-livedata-ktx:2.6.2`: LiveData support
- `activity-ktx`, `fragment-ktx`: by viewModels() delegate

### Key Files:
- Repository: `data/repository/*.kt` (3 files)
- ViewModels: Mỗi màn hình có 1 ViewModel riêng
- Views: Activities/Fragments chỉ observe và update UI
```

**Verify:** README.md cập nhật xong, nội dung rõ ràng.

---

## Summary

Plan này bao gồm **26 steps** chia thành 8 phases:

1. **Phase 1 (Steps 1-4):** Setup dependencies + tạo 3 Repository classes
2. **Phase 2 (Steps 5-8):** Auth screens - LoginViewModel + RegisterViewModel
3. **Phase 3 (Steps 9-14):** Home & Posts - HomeViewModel, CreatePostViewModel, MyPostsViewModel
4. **Phase 4 (Steps 15-18):** Detail & Requests - PostDetailViewModel, RequestsViewModel
5. **Phase 5 (Steps 19-22):** Profile - ProfileViewModel, EditProfileViewModel
6. **Phase 6 (Steps 23-24):** Admin - AdminViewModel
7. **Phase 7 (Step 25):** Final verification - Full app testing
8. **Phase 8 (Step 26):** Documentation update

**Thời gian ước tính:** 
- Phase 1-2: 2-3 giờ (setup + auth critical path)
- Phase 3-4: 4-5 giờ (home, posts, requests - phần lớn logic)
- Phase 5-6: 2-3 giờ (profile, admin - ít logic hơn)
- Phase 7-8: 1-2 giờ (testing & docs)
- **Tổng: ~10-13 giờ**

**Constraints tuân thủ:**
✅ Giữ nguyên toàn bộ UI/UX (không sửa XML layouts)
✅ AppDataStore giữ nguyên là singleton in-memory
✅ SessionManager và ProfileLocalStore không thay đổi
✅ Code compile thành công sau mỗi step
✅ Không break existing features
