
package com.example.baocaocuoiky.ui.home

object PostInputValidator {

    fun validate(
        title: String,
        description: String,
        phone: String
    ): Pair<String, String>? {

        return when {
            title.trim().length < 3 ->
                "title" to "Tên món đồ phải từ 3 ký tự"

            description.trim().length < 5 ->
                "description" to "Mô tả phải từ 5 ký tự"

            phone.isBlank() ->
                "contact" to "Vui lòng cập nhật số điện thoại trong hồ sơ"

            !Regex("^0[0-9]{9}$").matches(phone.trim()) ->
                "contact" to "Số điện thoại phải gồm 10 số và bắt đầu bằng 0"

            else -> null
        }
    }
}
