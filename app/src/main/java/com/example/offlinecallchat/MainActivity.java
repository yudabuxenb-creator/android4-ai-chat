package com.example.offlinecallchat;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;
import android.view.animation.RotateAnimation;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private TextToSpeech tts;
    private SpeechRecognizer speechRecognizer;
    private AudioManager audioManager;

    private TextView tvStatus;
    private LinearLayout chatContainer;
    private EditText etMessage;
    private Button btnSend;
    private Button btnSpeaker;
    private ScrollView scrollView;

    private LinearLayout layoutThinking;
    private ImageView ivThinkingStar;
    private TextView tvThinkingText;

    private boolean isTtsReady = false;
    private boolean isSpeakerOn = false;

    private List<TextToSpeech.EngineInfo> installedEngines = new ArrayList<TextToSpeech.EngineInfo>();
    private int currentEngineIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus = (TextView) findViewById(R.id.tvStatus);
        chatContainer = (LinearLayout) findViewById(R.id.chatContainer);
        etMessage = (EditText) findViewById(R.id.etMessage);
        btnSend = (Button) findViewById(R.id.btnSend);
        btnSpeaker = (Button) findViewById(R.id.btnSpeaker);
        scrollView = (ScrollView) findViewById(R.id.scrollView);

        layoutThinking = (LinearLayout) findViewById(R.id.layoutThinking);
        ivThinkingStar = (ImageView) findViewById(R.id.ivThinkingStar);
        tvThinkingText = (TextView) findViewById(R.id.tvThinkingText);

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        scanAndInitTtsEngines();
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

    private void scanAndInitTtsEngines() {
        tvStatus.setText("סורק מנועי דיבור במכשיר...");
        // אתחול ראשוני רק כדי לשלוף את רשימת המנועים המותקנים
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                installedEngines = tts.getEngines();
                StringBuilder report = new StringBuilder("מנועי דיבור שנמצאו במכשיר:\n");
                if (installedEngines == null || installedEngines.isEmpty()) {
                    report.append("• לא נמצאו מנועים מותקנים במערכת.");
                    addChatBubble(report.toString(), false);
                    tvStatus.setText("אין מנוע דיבור במכשיר");
                    return;
                }

                for (int i = 0; i < installedEngines.size(); i++) {
                    TextToSpeech.EngineInfo info = installedEngines.get(i);
                    report.append((i + 1)).append(". ").append(info.label)
                          .append(" (").append(info.name).append(")\n");
                }
                addChatBubble(report.toString().trim(), false);

                // סגירת המופע הזמני והתחלת בדיקה אוטומטית של כל מנוע
                tts.shutdown();
                currentEngineIndex = 0;
                tryNextEngine();
            }
        });
    }

    private void tryNextEngine() {
        if (currentEngineIndex >= installedEngines.size()) {
            tvStatus.setText("כל המנועים נבדקו (נסה ברירת מחדל)");
            // ניסיון אחרון עם מנוע ברירת המחדל ללא סינון שפה
            tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
                @Override
                public void onInit(int status) {
                    if (status == TextToSpeech.SUCCESS) {
                        isTtsReady = true;
                        attachTtsListener();
                        tvStatus.setText("פעיל: מנוע ברירת מחדל");
                        addChatBubble("חובר למנוע ברירת המחדל של המכשיר. נסה לשלוח הודעה לבדיקה.", false);
                    } else {
                        tvStatus.setText("שגיאה: אף מנוע לא הצליח להיטען");
                    }
                }
            });
            return;
        }

        final TextToSpeech.EngineInfo engine = installedEngines.get(currentEngineIndex);
        tvStatus.setText("בודק: " + engine.label + "...");

        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                if (status == TextToSpeech.SUCCESS) {
                    int resHe = tts.setLanguage(new Locale("he"));
                    if (resHe == TextToSpeech.LANG_MISSING_DATA || resHe == TextToSpeech.LANG_NOT_SUPPORTED) {
                        resHe = tts.setLanguage(new Locale("he", "IL"));
                    }

                    if (resHe != TextToSpeech.LANG_MISSING_DATA && resHe != TextToSpeech.LANG_NOT_SUPPORTED) {
                        // נמצא מנוע שתומך בעברית!
                        isTtsReady = true;
                        attachTtsListener();
                        tvStatus.setText("מחובר בעברית: " + engine.label);
                        addChatBubble("הצלחה! מחובר למנוע: " + engine.label + " (תומך בעברית).", false);
                        return;
                    } else {
                        // המנוע עובד אבל בלי עברית - נשמור כאופציה אם אין עברית במכשיר
                        addChatBubble("מנוע " + engine.label + " פעיל, אך ללא חבילת שפה עברית.", false);
                    }
                } else {
                    addChatBubble("מנוע " + engine.label + " נכשל באתחול.", false);
                }

                // מעבר לבדיקת המנוע הבא ברשימה
                tts.shutdown();
                currentEngineIndex++;
                tryNextEngine();
            }
        }, engine.name);
    }

    private void attachTtsListener() {
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        tvStatus.setText("מקריא לקו...");
                        startThinkingAnimation("מקריא הודעה...");
                    }
                });
            }

            @Override
            public void onDone(String utteranceId) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        tvStatus.setText("ממתין לתשובה מהקו...");
                        startThinkingAnimation("Gemini חושב ומקשיב לתשובה...");
                        startListeningToCall();
                    }
                });
            }

            @Override
            public void onError(String utteranceId) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        stopThinkingAnimation();
                        tvStatus.setText("שגיאה בהקראה");
                    }
                });
            }
        });
    }

    private void sendMessageToCall(String message) {
        if (!isTtsReady) {
            Toast.makeText(this, "מנוע הדיבור עדיין נבדק", Toast.LENGTH_SHORT).show();
            return;
        }

        // העלאת עוצמת השמע בכל הערוצים הרלוונטיים
        int maxMedia = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxMedia, 0);

        int maxVoice = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL);
        audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxVoice, 0);

        int maxSystem = audioManager.getStreamMaxVolume(AudioManager.STREAM_SYSTEM);
        audioManager.setStreamVolume(AudioManager.STREAM_SYSTEM, maxSystem, 0);

        addChatBubble(message, true);
        startThinkingAnimation("שולח הודעה...");

        HashMap<String, String> params = new HashMap<String, String>();
        params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "MSG_ID");
        // ניתוב לערוץ השיחה הראשי כדי שיישמע גם בזמן שיחת טלפון
        params.put(TextToSpeech.Engine.KEY_PARAM_STREAM, String.valueOf(AudioManager.STREAM_VOICE_CALL));

        tts.speak(message, TextToSpeech.QUEUE_FLUSH, params);
    }

    private void toggleSpeakerphone() {
        isSpeakerOn = !isSpeakerOn;
        if (isSpeakerOn) {
            audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
            audioManager.setSpeakerphoneOn(true);
            int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL);
            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxVol, 0);
            btnSpeaker.setText("רמקול: פועל");
            btnSpeaker.setTextColor(Color.parseColor("#0D652D"));
        } else {
            audioManager.setSpeakerphoneOn(false);
            audioManager.setMode(AudioManager.MODE_NORMAL);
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
        if (speechRecognizer == null) return;

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "he-IL");
        intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);

        try {
            speechRecognizer.startListening(intent);
        } catch (Exception e) {
            stopThinkingAnimation();
            tvStatus.setText("האזן לתשובה ברמקול");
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

            @Override
            public void onEndOfSpeech() {
                startThinkingAnimation("מעבד תשובה...");
            }

            @Override
            public void onError(int error) {
                stopThinkingAnimation();
                tvStatus.setText("מוכן לשליחה");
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
