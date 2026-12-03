package com.example.offlinecallchat;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;

public class MainActivity extends Activity implements TextToSpeech.OnInitListener {

    private TextToSpeech tts;
    private SpeechRecognizer speechRecognizer;
    private AudioManager audioManager;

    private TextView tvStatus;
    private TextView tvChatLog;
    private EditText etMessage;
    private Button btnSend;
    private Button btnSpeaker;
    private ScrollView scrollView;

    private boolean isTtsReady = false;
    private boolean isSpeakerOn = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus = (TextView) findViewById(R.id.tvStatus);
        tvChatLog = (TextView) findViewById(R.id.tvChatLog);
        etMessage = (EditText) findViewById(R.id.etMessage);
        btnSend = (Button) findViewById(R.id.btnSend);
        btnSpeaker = (Button) findViewById(R.id.btnSpeaker);
        scrollView = (ScrollView) findViewById(R.id.scrollView);

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        tts = new TextToSpeech(this, this);
        setupSpeechRecognizer();

        btnSpeaker.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleSpeakerphone();
            }
        });

        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = etMessage.getText().toString().trim();
                if (!text.isEmpty()) {
                    sendMessageToCall(text);
                    etMessage.setText("");
                }
            }
        });
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            int result = tts.setLanguage(new Locale("he", "IL"));
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tvStatus.setText("חסרה חבילת עברית ב-TTS!");
                Toast.makeText(this, "יש להתקין מנוע דיבור בעברית בהגדרות המכשיר", Toast.LENGTH_LONG).show();
            } else {
                isTtsReady = true;
                tvStatus.setText("מוכן לשליחה (עברית)");
            }

            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String utteranceId) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvStatus.setText("מקריא הודעה לשיחה...");
                        }
                    });
                }

                @Override
                public void onDone(String utteranceId) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvStatus.setText("מאזין לתשובה מהקו...");
                            startListeningToCall();
                        }
                    });
                }

                @Override
                public void onError(String utteranceId) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvStatus.setText("שגיאה בהקראה");
                        }
                    });
                }
            });
        } else {
            tvStatus.setText("שגיאה באתחול מנוע TTS");
        }
    }

    private void sendMessageToCall(String message) {
        if (!isTtsReady) {
            Toast.makeText(this, "מנוע הדיבור עדיין לא מוכן", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!isSpeakerOn) {
            toggleSpeakerphone();
        }

        appendChat("אני: " + message);

        HashMap<String, String> params = new HashMap<String, String>();
        params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "MSG_ID");
        tts.speak(message, TextToSpeech.QUEUE_FLUSH, params);
    }

    private void toggleSpeakerphone() {
        isSpeakerOn = !isSpeakerOn;
        audioManager.setMode(AudioManager.MODE_IN_CALL);
        audioManager.setSpeakerphoneOn(isSpeakerOn);

        if (isSpeakerOn) {
            int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL);
            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxVol, 0);
            btnSpeaker.setText("רמקול: פועל");
        } else {
            btnSpeaker.setText("רמקול: כבוי");
        }
    }

    private void startListeningToCall() {
        if (speechRecognizer == null) return;

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "he-IL");
        intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);

        try {
            speechRecognizer.startListening(intent);
        } catch (Exception e) {
            tvStatus.setText("אין מנוע זיהוי דיבור אופליין");
        }
    }

    private void setupSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            return;
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {
                tvStatus.setText("מעבד תשובה...");
            }

            @Override
            public void onError(int error) {
                tvStatus.setText("המתן לתשובה קולית ברמקול (קוד: " + error + ")");
            }

            @Override
            public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    appendChat("AI: " + matches.get(0));
                }
                tvStatus.setText("מוכן לשליחה");
            }

            @Override public void onPartialResults(Bundle partialResults) {}
            @Override public void onEvent(int eventType, Bundle params) {}
        });
    }

    private void appendChat(final String line) {
        tvChatLog.append(line + "\n\n");
        scrollView.post(new Runnable() {
            @Override
            public void run() {
                scrollView.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
        super.onDestroy();
    }
}
