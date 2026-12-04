package com.vandam.nts.light

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.sdk.shared.LightServerData
import kotlinx.coroutines.flow.StateFlow

@EntryPoint
object NtsEntryPoint : LightEntryPoint {
    // Station details start loading with the tool, so the playing screen can open complete.
    override suspend fun onToolCreate(serverData: StateFlow<LightServerData?>) {
        Radio.start()
    }
}
