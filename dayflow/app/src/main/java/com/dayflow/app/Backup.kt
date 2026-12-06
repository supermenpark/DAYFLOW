package com.dayflow.app

import android.app.Activity
import android.widget.Toast

// 예전 백업 도구 자리. 실제 백업·복구는 DataMirror.kt가 맡습니다.
object Backup {

    fun export(a: Activity) {
        val ok = DataMirror.isReady(a) && DataMirror.save(a)
        Toast.makeText(
            a,
            if (ok) "문서/DAYFLOW 폴더에 백업했어요" else "백업하지 못했어요",
            Toast.LENGTH_LONG
        ).show()
    }

    fun import(a: Activity, onDone: () -> Unit) {
        val text = DataMirror.readLatest(a)
        if (text != null && DataMirror.restore(a, text) >= 0) {
            DataMirror.markReady(a)
            Toast.makeText(a, "백업을 불러왔어요", Toast.LENGTH_LONG).show()
            onDone()
        } else {
            Toast.makeText(a, "백업 파일을 찾지 못했어요", Toast.LENGTH_LONG).show()
        }
    }
}
