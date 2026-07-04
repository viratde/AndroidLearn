package com.codeancy.androidlearn

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.codeancy.androidlearn.ui.theme.AndroidLearnTheme

class B : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AndroidLearnTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("B@${Integer.toHexString(hashCode())} task=$taskId")
                        Button(
                            onClick = {
                                startActivity(Intent(this@B, MainActivity::class.java))
                            }
                        ) {
                            Text("Launch MainActivity")
                        }
                        Button(
                            onClick = {
                                setResult(10, Intent())
                                finish()
                            }
                        ) {
                            Text("Go Back (finish)")
                        }
                        Button(
                            onClick = {
                                startActivity(
                                    Intent(this@B, B::class.java)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                                )
                            }
                        ) {
                            Text("Launch B (MULTIPLE_TASK)")
                        }
                    }
                }
            }
        }
    }

}