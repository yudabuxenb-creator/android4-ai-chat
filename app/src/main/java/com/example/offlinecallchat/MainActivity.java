package com.example.offlinecallchat;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.telephony.TelephonyManager;
import android.view.Gravity;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;
import android.view.animation.RotateAnimation;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private EspeakNative espeakEngine;
    private SpeechRecognizer speechRecognizer;
    private AudioManager audioManager;
    private Handler uiHandler = new Handler();

    private TextView tvStatus;
    private LinearLayout chatContainer;
    private AutoCompleteTextView etMessage;
    private Button btnSend;
    private Button btnSpeaker;
    private ScrollView scrollView;

    private LinearLayout layoutThinking;
    private ImageView ivThinkingStar;
    private TextView tvThinkingText;

    private boolean isEngineReady = false;
    private boolean isSpeakerOn = false;

    private ArrayAdapter<String> autoCompleteAdapter;
    private List<String> dictionaryWords;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus = (TextView) findViewById(R.id.tvStatus);
        chatContainer = (LinearLayout) findViewById(R.id.chatContainer);
        etMessage = (AutoCompleteTextView) findViewById(R.id.etMessage);
        btnSend = (Button) findViewById(R.id.btnSend);
        btnSpeaker = (Button) findViewById(R.id.btnSpeaker);
        scrollView = (ScrollView) findViewById(R.id.scrollView);

        layoutThinking = (LinearLayout) findViewById(R.id.layoutThinking);
        ivThinkingStar = (ImageView) findViewById(R.id.ivThinkingStar);
        tvThinkingText = (TextView) findViewById(R.id.tvThinkingText);

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        setupAutoCompleteDictionary();
        initEmbeddedEspeak();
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
                    learnNewPhrase(text);
                    sendMessageToCall(text);
                    etMessage.setText("");
                }
            }
        });
    }

    private void setupAutoCompleteDictionary() {
        prefs = getSharedPreferences("hebrew_autocomplete_prefs", MODE_PRIVATE);

        String[] basePhrases = new String[]{
                "שלום",
                "שלום, מה נשמע",
                "שלום, אתה שומע",
                "אתה שומע",
                "אני רוצה",
                "אני רוצה לבדוק",
                "תבדוק לי יומן",
                "מה הלוז שלי היום",
                "מה השעה",
                "תזכיר לי",
                "תשלח מייל",
                "תודה רבה",
                "בסדר גמור",
                "כן, תמשיך",
                "לא, תודה",
                "תחזור על זה שוב",
                "רגע אחד בבקשה",
                "מורשת אברהם",
                "ירושלים"
        };

        Set<String> savedSet = prefs.getStringSet("words", new HashSet<String>());
        Set<String> merged = new HashSet<String>(Arrays.asList(basePhrases));
        merged.addAll(savedSet);

        dictionaryWords = new ArrayList<String>(merged);
        autoCompleteAdapter = new ArrayAdapter<String>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                dictionaryWords
        );
        etMessage.setAdapter(autoCompleteAdapter);
    }

    private void learnNewPhrase(String phrase) {
        if (!dictionaryWords.contains(phrase)) {
            dictionaryWords.add(phrase);
            autoCompleteAdapter.add(phrase);
            autoCompleteAdapter.notifyDataSetChanged();

            Set<String> savedSet = new HashSet<String>(prefs.getStringSet("words", new HashSet<String>()));
            savedSet.add(phrase);
            prefs.edit().putStringSet("words", savedSet).apply();
        }
    }

    private void initEmbeddedEspeak() {
        tvStatus.setText("טוען מנוע דיבור עברי...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                espeakEngine = new EspeakNative();
                final boolean ok = espeakEngine.setup(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        isEngineReady = ok;
                        if (ok) {
                            tvStatus.setText("מוכן לשיחה (עברית)");
                            addChatBubble("מנוע הדיבור מוכן! הקלד התחלה של מילה להשלמה אוטומטית.", false);
                        } else {
                            tvStatus.setText("שגיאה בטעינת מנוע הדיבור");
                        }
                    }
                });
            }
        }).start();
    }

    private void sendMessageToCall(final String hebrewMessage) {
        if (!isEngineReady) {
            Toast.makeText(this, "מנוע הדיבור עדיין נטען...", Toast.LENGTH_SHORT).show();
            return;
        }

        addChatBubble(hebrewMessage, true);
        startThinkingAnimation("מקריא לקו בעברית...");
        tvStatus.setText("מקריא...");

        TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        final boolean isInCall = (tm != null && tm.getCallState() == TelephonyManager.CALL_STATE_OFFHOOK);

        if (isInCall && !isSpeakerOn) {
            audioManager.setSpeakerphoneOn(true);
            isSpeakerOn = true;
            btnSpeaker.setText("רמקול: פועל");
            btnSpeaker.setTextColor(Color.parseColor("#0D652D"));
        }

        final int targetStream = AudioManager.STREAM_MUSIC;
        int maxVol = audioManager.getStreamMaxVolume(targetStream);
        audioManager.setStreamVolume(targetStream, maxVol, 0);

        new Thread(new Runnable() {
            @Override
            public void run() {
                espeakEngine.speak(hebrewMessage, targetStream, new Runnable() {
                    @Override
                    public void run() {
                        uiHandler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                tvStatus.setText("מקשיב לתשובת הקו...");
                                startThinkingAnimation("מקשיב ומתמלל את תשובת ה-AI...");
                                startListeningToCall();
                            }
                        }, 450);
                    }
                });
            }
        }).start();
    }

    private void toggleSpeakerphone() {
        isSpeakerOn = !isSpeakerOn;
        if (isSpeakerOn) {
            audioManager.setSpeakerphoneOn(true);
            int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL);
            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxVol, 0);
            btnSpeaker.setText("רמקול: פועל");
            btnSpeaker.setTextColor(Color.parseColor("#0D652D"));
        } else {
            audioManager.setSpeakerphoneOn(false);
            btnSpeaker.setText("רמקול: כבוי");
            btnSpeaker.setTextColor(Color.parseColor("#1A73E8"));
        }
    }

    private void startThinkingAnimation(String label) {
        tvThinkingText.setText(label);
        layoutThinking.setVisibility(View.VISIBLE);

        RotateAnimation rotate = new RotateAnimation(
                0f, 360f,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
        );
        rotate.setDuration(1800);
        rotate.setRepeatCount(Animation.INFINITE);
        rotate.setInterpolator(new LinearInterpolator());
        ivThinkingStar.startAnimation(rotate);
    }

    private void stopThinkingAnimation() {
        ivThinkingStar.clearAnimation();
        layoutThinking.setVisibility(View.GONE);
    }

    private void addChatBubble(String text, boolean isUser) {
        LinearLayout row = new LinearLayout(this);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 8, 0, 8);
        row.setGravity(isUser ? Gravity.RIGHT : Gravity.LEFT);

        if (!isUser) {
            ImageView star = new ImageView(this);
            LinearLayout.LayoutParams starParams = new LinearLayout.LayoutParams(44, 44);
            starParams.setMargins(0, 8, 12, 0);
            star.setLayoutParams(starParams);
            star.setImageResource(R.drawable.ic_gemini_star);
            row.addView(star);
        }

        TextView bubble = new TextView(this);
        LinearLayout.LayoutParams bubbleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        bubble.setLayoutParams(bubbleParams);
        bubble.setText(text);
        bubble.setTextSize(15);
        bubble.setTextColor(Color.parseColor("#1F1F1F"));
        bubble.setPadding(28, 18, 28, 18);
        bubble.setBackgroundResource(isUser ? R.drawable.bg_bubble_user : R.drawable.bg_bubble_ai);

        row.addView(bubble);
        chatContainer.addView(row);

        scrollView.post(new Runnable() {
            @Override
            public void run() {
                scrollView.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    private void startListeningToCall() {
        if (speechRecognizer == null) {
            stopThinkingAnimation();
            tvStatus.setText("אין זיהוי דיבור במכשיר");
            addChatBubble("(זיהוי דיבור קולי לא מותקן במכשיר זה — האזן ברמקול)", false);
            return;
        }

        try {
            speechRecognizer.cancel();
        } catch (Exception ignored) {}

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "he-IL");
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L);

        try {
            speechRecognizer.startListening(intent);
        } catch (Exception e) {
            stopThinkingAnimation();
            tvStatus.setText("שגיאה בהפעלת מיקרופון");
        }
    }

    private void setupSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = null;
            return;
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {
                tvStatus.setText("מקשיב כעת לקו...");
            }
            @Override public void onBeginningOfSpeech() {
                tvStatus.setText("מזהה דיבור מהקו...");
            }
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}

            @Override
            public void onEndOfSpeech() {
                startThinkingAnimation("מתמלל תשובה...");
            }

            @Override
            public void onError(int error) {
                stopThinkingAnimation();
                tvStatus.setText("לא נקלט דיבור (קוד " + error + ")");
            }

            @Override
            public void onResults(Bundle results) {
                stopThinkingAnimation();
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    addChatBubble(matches.get(0), false);
                }
                tvStatus.setText("מוכן לשליחה");
            }

            @Override public void onPartialResults(Bundle partialResults) {}
            @Override public void onEvent(int eventType, Bundle params) {}
        });
    }

    @Override
    protected void onDestroy() {
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
        super.onDestroy();
    }
}
