package com.outlookmanager.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.outlookmanager.app.data.AppDatabase
import com.outlookmanager.app.data.AppSettings
import com.outlookmanager.app.data.SortMode
import kotlinx.coroutines.runBlocking

fun testApp(): OutlookManagerApp = ApplicationProvider.getApplicationContext()

/** 在仪器化测试线程里同步执行主线程代码（ProfileStore 的接口都要求在主线线程调用）。 */
fun onMain(block: () -> Unit) {
    InstrumentationRegistry.getInstrumentation().runOnMainSync(block)
}

/** 每个测试开始前重置数据库、排序设置与补删队列。 */
fun resetAppData(app: OutlookManagerApp = testApp()) {
    runBlocking {
        AppDatabase.getInstance(app).accountDao().deleteAll()
    }
    AppSettings(app).sortMode = SortMode.ADDED_ASC
    app.getSharedPreferences("profile_cleanup", Context.MODE_PRIVATE)
        .edit().clear().commit()
}