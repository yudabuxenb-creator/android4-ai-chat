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
import android.telephony.TelephonyManager;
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

        initGoogleTtsWithPhoneticHebrew();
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

    private void initGoogleTtsWithPhoneticHebrew() {
        tvStatus.setText("מתחבר למנוע הקול של גוגל...");
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                if (status == TextToSpeech.SUCCESS) {
                    tts.setLanguage(Locale.US);
                    tts.setSpeechRate(0.92f);
                    isTtsReady = true;
                    attachTtsListener();
                    tvStatus.setText("מוכן (הקראה פונטית פעילה)");
                    addChatBubble("מחובר למנוע הקול של גוגל. כתוב בעברית ולחץ שלח לבדיקה.", false);
                } else {
                    tvStatus.setText("שגיאה בהפעלת מנוע הקול");
                    addChatBubble("לא ניתן להפעיל את מנוע הקול של גוגל.", false);
                }
            }
        }, "com.google.android.tts");
    }

    private void attachTtsListener() {
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String utteranceId) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        tvStatus.setText("מקריא...");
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

    private void sendMessageToCall(String hebrewMessage) {
        if (!isTtsReady) {
            Toast.makeText(this, "מנוע הדיבור עדיין מאתחל", Toast.LENGTH_SHORT).show();
            return;
        }

        // מציג בצ'אט את הטקסט העברי המקורי
        addChatBubble(hebrewMessage, true);
        startThinkingAnimation("מקריא הודעה...");

        // ממיר לצלילים פונטיים באנגלית מאחורי הקלעים עבור מנוע גוגל
        String spokenText = convertHebrewToPhoneticEnglish(hebrewMessage);

        TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        boolean isInCall = (tm != null && tm.getCallState() == TelephonyManager.CALL_STATE_OFFHOOK);
        int targetStream = isInCall ? AudioManager.STREAM_VOICE_CALL : AudioManager.STREAM_MUSIC;

        int maxVol = audioManager.getStreamMaxVolume(targetStream);
        audioManager.setStreamVolume(targetStream, maxVol, 0);

        HashMap<String, String> params = new HashMap<String, String>();
        params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "MSG_ID");
        params.put(TextToSpeech.Engine.KEY_PARAM_STREAM, String.valueOf(targetStream));

        tts.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params);
    }

    // המרת מילים ואותיות בעברית להגייה פונטית טבעית באנגלית
    private String convertHebrewToPhoneticEnglish(String input) {
        String text = input;

        // מילון מילים נפוצות להגייה מדויקת במיוחד
        text = text.replace("שלום", "shalom");
        text = text.replace("היי", "hi");
        text = text.replace("כן", "ken");
        text = text.replace("לא", "lo");
        text = text.replace("תודה", "toda");
        text = text.replace("בבקשה", "bevakasha");
        text = text.replace("מה נשמע", "ma nishma");
        text = text.replace("מה שלומך", "ma shlomcha");
        text = text.replace("אני", "ani");
        text = text.replace("אתה", "ata");
        text = text.replace("יומן", "yoman");
        text = text.replace("תבדוק", "tivdok");
        text = text.replace("תשלח", "tishlach");
        text = text.replace("מייל", "mail");
        text = text.replace("הודעה", "hoda-a");
        text = text.replace("היום", "hayom");
        text = text.replace("מחר", "machar");
        text = text.replace("שעה", "sha-a");
        text = text.replace("דקה", "daka");
        text = text.replace("רגע", "rega");
        text = text.replace("טוב", "tov");
        text = text.replace("בסדר", "beseder");
        text = text.replace("סליחה", "slicha");
        text = text.replace("למה", "lama");
        text = text.replace("איך", "eich");
        text = text.replace("מתי", "matai");
        text = text.replace("איפה", "eifo");
        text = text.replace("כמה", "kama");

        // המרת אותיות בודדות לשאר המילים בעברית
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean isEndOfWord = (i == text.length() - 1) || !isHebrewLetter(text.charAt(i + 1));
            boolean isStartOfWord = (i == 0) || !isHebrewLetter(text.charAt(i - 1));

            switch (c) {
                case 'א': sb.append(isStartOfWord ? "a" : "a"); break;
                case 'ב': sb.append(isStartOfWord ? "ba" : "v"); break;
                case 'ג': sb.append("ga"); break;
                case 'ד': sb.append("da"); break;
                case 'ה': sb.append(isEndOfWord ? "a" : "ha"); break;
                case 'ו': sb.append(isStartOfWord ? "ve" : "o"); break;
                case 'ז': sb.append("za"); break;
                case 'ח': sb.append("cha"); break;
                case 'ט': sb.append("ta"); break;
                case 'י': sb.append(isStartOfWord ? "ye" : "i"); break;
                case 'כ': sb.append(isStartOfWord ? "ka" : "cha"); break;
                case 'ך': sb.append("ch"); break;
                case 'ל': sb.append("la"); break;
                case 'מ': sb.append("ma"); break;
                case 'ם': sb.append("m"); break;
                case 'נ': sb.append("na"); break;
                case 'ן': sb.append("n"); break;
                case 'ס': sb.append("sa"); break;
                case 'ע': sb.append("a"); break;
                case 'פ': sb.append(isStartOfWord ? "pa" : "fa"); break;
                case 'ף': sb.append("f"); break;
                case 'צ': sb.append("tsa"); break;
                case 'ץ': sb.append("ts"); break;
                case 'ק': sb.append("ka"); break;
                case 'ר': sb.append("ra"); break;
                case 'ש': sb.append("sha"); break;
                case 'ת': sb.append(isEndOfWord ? "t" : "ta"); break;
                default: sb.append(c); break;
            }
        }
        return sb.toString();
    }

    private boolean isHebrewLetter(char c) {
        return c >= '\u0590' && c <= '\u05FF';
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
