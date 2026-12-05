package com.example.offlinecallchat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.telephony.TelephonyManager;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;
import android.view.animation.RotateAnimation;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MultiAutoCompleteTextView;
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
    private OfflineHebrewSttEngine sttEngine;
    private AudioManager audioManager;
    private Handler uiHandler = new Handler();

    private TextView tvStatus;
    private TextView tvRate;
    private LinearLayout chatContainer;
    private LinearLayout quickBar;
    private MultiAutoCompleteTextView etMessage;
    private Button btnSend;
    private Button btnSpeaker;
    private Button btnCall;
    private Button btnSetNumber;
    private Button btnListen;
    private Button btnSlower;
    private Button btnFaster;
    private ScrollView scrollView;

    private LinearLayout layoutThinking;
    private ImageView ivThinkingStar;
    private TextView tvThinkingText;

    private boolean isEngineReady = false;
    private boolean isSpeakerOn = false;
    private int currentRate = 132;

    private ArrayAdapter<String> autoCompleteAdapter;
    private List<String> dictionaryWords;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus = (TextView) findViewById(R.id.tvStatus);
        tvRate = (TextView) findViewById(R.id.tvRate);
        chatContainer = (LinearLayout) findViewById(R.id.chatContainer);
        quickBar = (LinearLayout) findViewById(R.id.quickBar);
        etMessage = (MultiAutoCompleteTextView) findViewById(R.id.etMessage);
        btnSend = (Button) findViewById(R.id.btnSend);
        btnSpeaker = (Button) findViewById(R.id.btnSpeaker);
        btnCall = (Button) findViewById(R.id.btnCall);
        btnSetNumber = (Button) findViewById(R.id.btnSetNumber);
        btnListen = (Button) findViewById(R.id.btnListen);
        btnSlower = (Button) findViewById(R.id.btnSlower);
        btnFaster = (Button) findViewById(R.id.btnFaster);
        scrollView = (ScrollView) findViewById(R.id.scrollView);

        layoutThinking = (LinearLayout) findViewById(R.id.layoutThinking);
        ivThinkingStar = (ImageView) findViewById(R.id.ivThinkingStar);
        tvThinkingText = (TextView) findViewById(R.id.tvThinkingText);

        tvRate.setText(String.valueOf(currentRate));
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        sttEngine = new OfflineHebrewSttEngine(this);

        setupAutoCompleteDictionary();
        setupQuickButtonsBar();
        initEmbeddedEspeak();

        btnCall.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String savedNumber = prefs.getString("ai_phone_number", "").trim();
                if (savedNumber.isEmpty()) {
                    showSetPhoneNumberDialog(true);
                } else {
                    dialNumber(savedNumber);
                }
            }
        });

        btnSetNumber.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSetPhoneNumberDialog(false);
            }
        });

        btnSpeaker.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleSpeakerphone();
            }
        });

        btnListen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (sttEngine.isListening()) {
                    sttEngine.stopListening();
                } else {
                    triggerOfflineListening();
                }
            }
        });

        btnSlower.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentRate > 90) {
                    currentRate -= 10;
                    tvRate.setText(String.valueOf(currentRate));
                    if (isEngineReady) espeakEngine.setRate(currentRate);
                }
            }
        });

        btnFaster.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentRate < 190) {
                    currentRate += 10;
                    tvRate.setText(String.valueOf(currentRate));
                    if (isEngineReady) espeakEngine.setRate(currentRate);
                }
            }
        });

        etMessage.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEND ||
                        (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    triggerSendFromInput();
                    return true;
                }
                return false;
            }
        });

        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                triggerSendFromInput();
            }
        });
    }

    private void triggerOfflineListening() {
        btnListen.setText("עצור");
        btnListen.setTextColor(Color.RED);
        startThinkingAnimation("Gemini מקשיב ומפענח עברית...");

        sttEngine.startListening(new OfflineHebrewSttEngine.SttCallback() {
            @Override
            public void onStatus(final String statusText) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        tvStatus.setText(statusText);
                        tvThinkingText.setText(statusText);
                    }
                });
            }

            @Override
            public void onResult(final String hebrewText) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        btnListen.setText("הקשב");
                        btnListen.setTextColor(Color.parseColor("#B06000"));
                        stopThinkingAnimation();
                        addChatBubble(hebrewText, false);
                        tvStatus.setText("פוענח בהצלחה");
                    }
                });
            }

            @Override
            public void onError(final String errorMsg) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        btnListen.setText("הקשב");
                        btnListen.setTextColor(Color.parseColor("#B06000"));
                        stopThinkingAnimation();
                        tvStatus.setText(errorMsg);
                    }
                });
            }
        });
    }

    private void showSetPhoneNumberDialog(final boolean dialAfterSave) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("מספר לחיוג (אופציונלי)");
        builder.setMessage("הזן מספר טלפון לשמירה עבור כפתור 'חייג':");

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_PHONE);
        input.setHint("הקלד מספר טלפון...");
        input.setText(prefs.getString("ai_phone_number", ""));
        builder.setView(input);

        builder.setPositiveButton(dialAfterSave ? "שמור וחייג" : "שמור", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String num = input.getText().toString().trim();
                prefs.edit().putString("ai_phone_number", num).apply();
                if (!num.isEmpty()) {
                    Toast.makeText(MainActivity.this, "נשמר: " + num, Toast.LENGTH_SHORT).show();
                    if (dialAfterSave) {
                        dialNumber(num);
                    }
                }
            }
        });

        builder.setNegativeButton("ביטול", null);
        builder.show();
    }

    private void dialNumber(String phoneNumber) {
        try {
            Intent callIntent = new Intent(Intent.ACTION_CALL);
            callIntent.setData(Uri.parse("tel:" + phoneNumber));
            startActivity(callIntent);
            uiHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!isSpeakerOn) toggleSpeakerphone();
                }
            }, 1500);
        } catch (Exception e) {
            Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phoneNumber));
            startActivity(dialIntent);
        }
    }

    private void triggerSendFromInput() {
        String text = etMessage.getText().toString().trim();
        if (!text.isEmpty()) {
            learnWordsFromSentence(text);
            sendMessageToCall(text);
            etMessage.setText("");
        }
    }

    private void setupQuickButtonsBar() {
        String[] quickPhrases = new String[]{
                "כן", "לא", "שלום", "תבדוק לי יומן", "מה הלוז שלי היום", "תשלח מייל", "תחזור על זה", "תודה"
        };

        for (final String phrase : quickPhrases) {
            Button btn = new Button(this);
            btn.setText(phrase);
            btn.setTextSize(12);
            btn.setPadding(16, 4, 16, 4);
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendMessageToCall(phrase);
                }
            });
            quickBar.addView(btn);
        }

        final String[] dtmfKeys = new String[]{"1", "2", "3", "#", "*"};
        final int[] dtmfTones = new int[]{
                ToneGenerator.TONE_DTMF_1,
                ToneGenerator.TONE_DTMF_2,
                ToneGenerator.TONE_DTMF_3,
                ToneGenerator.TONE_DTMF_P,
                ToneGenerator.TONE_DTMF_S
        };

        for (int i = 0; i < dtmfKeys.length; i++) {
            final String label = dtmfKeys[i];
            final int tone = dtmfTones[i];
            Button dtmfBtn = new Button(this);
            dtmfBtn.setText("[" + label + "]");
            dtmfBtn.setTextSize(12);
            dtmfBtn.setTextColor(Color.parseColor("#1A73E8"));
            dtmfBtn.setPadding(14, 4, 14, 4);
            dtmfBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    playDtmfTone(tone, label);
                }
            });
            quickBar.addView(dtmfBtn);
        }
    }

    private void playDtmfTone(int toneType, String label) {
        try {
            ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
            tg.startTone(toneType, 250);
            tvStatus.setText("נשלח מקש: " + label);
        } catch (Exception ignored) {}
    }

    private void setupAutoCompleteDictionary() {
        prefs = getSharedPreferences("hebrew_words_prefs", MODE_PRIVATE);

        String[] baseWords = new String[]{
                "שלום", "אתה", "שומע", "אני", "רוצה", "לבדוק", "תבדוק", "לי",
                "יומן", "לוז", "היום", "מחר", "שעה", "מה", "נשמע", "תזכיר",
                "תשלח", "מייל", "תודה", "רבה", "בסדר", "גמור", "תמשיך",
                "תחזור", "שוב", "רגע", "אחד", "בבקשה", "מורשת", "אברהם", "ירושלים"
        };

        Set<String> savedSet = prefs.getStringSet("words", new HashSet<String>());
        Set<String> merged = new HashSet<String>(Arrays.asList(baseWords));
        merged.addAll(savedSet);

        dictionaryWords = new ArrayList<String>(merged);
        autoCompleteAdapter = new ArrayAdapter<String>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                dictionaryWords
        );
        etMessage.setAdapter(autoCompleteAdapter);
        etMessage.setTokenizer(new SpaceTokenizer());
    }

    private void learnWordsFromSentence(String sentence) {
        String[] parts = sentence.split("\\s+");
        Set<String> savedSet = new HashSet<String>(prefs.getStringSet("words", new HashSet<String>()));
        boolean changed = false;
        for (String w : parts) {
            String clean = w.replaceAll("[^\\u0590-\\u05FFa-zA-Z0-9]", "");
            if (clean.length() >= 2 && !dictionaryWords.contains(clean)) {
                dictionaryWords.add(clean);
                autoCompleteAdapter.add(clean);
                savedSet.add(clean);
                changed = true;
            }
        }
        if (changed) {
            autoCompleteAdapter.notifyDataSetChanged();
            prefs.edit().putStringSet("words", savedSet).apply();
        }
    }

    public static class SpaceTokenizer implements MultiAutoCompleteTextView.Tokenizer {
        @Override
        public int findTokenStart(CharSequence text, int cursor) {
            int i = cursor;
            while (i > 0 && text.charAt(i - 1) != ' ') {
                i--;
            }
            return i;
        }

        @Override
        public int findTokenEnd(CharSequence text, int cursor) {
            int i = cursor;
            int len = text.length();
            while (i < len) {
                if (text.charAt(i) == ' ') return i;
                i++;
            }
            return len;
        }

        @Override
        public CharSequence terminateToken(CharSequence text) {
            int i = text.length();
            while (i > 0 && text.charAt(i - 1) == ' ') i--;
            if (i > 0 && text.charAt(i - 1) == ' ') return text;
            return text + " ";
        }
    }

    private void initEmbeddedEspeak() {
        tvStatus.setText("טוען מנוע עברית אופליין...");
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
                            tvStatus.setText("מוכן (Whisper + eSpeak אופליין)");
                            addChatBubble("Gemini אופליין מוכן! הקלד הודעה או לחץ 'הקשב' לתמלול.", false);
                        } else {
                            tvStatus.setText("שגיאה בטעינת מנוע הדיבור");
                        }
                    }
                });
            }
        }).start();
    }

    private void sendMessageToCall(final String rawHebrewMessage) {
        if (!isEngineReady) {
            Toast.makeText(this, "מנוע הדיבור עדיין נטען...", Toast.LENGTH_SHORT).show();
            return;
        }

        sttEngine.stopListening();
        addChatBubble(rawHebrewMessage, true);
        final String phoneticText = HebrewPhoneticNormalizer.normalize(rawHebrewMessage);

        startThinkingAnimation("Gemini מקריא בעברית...");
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
                espeakEngine.speak(phoneticText, targetStream, new Runnable() {
                    @Override
                    public void run() {
                        uiHandler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                triggerOfflineListening();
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
            btnSpeaker.setText("רמקול");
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

    private void addChatBubble(final String text, boolean isUser) {
        LinearLayout row = new LinearLayout(this);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 6, 0, 6);
        row.setGravity(isUser ? Gravity.RIGHT : Gravity.LEFT);

        if (!isUser) {
            ImageView star = new ImageView(this);
            LinearLayout.LayoutParams starParams = new LinearLayout.LayoutParams(38, 38);
            starParams.setMargins(0, 6, 10, 0);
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
        bubble.setTextSize(14);
        bubble.setTextColor(Color.parseColor("#1F1F1F"));
        bubble.setPadding(24, 14, 24, 14);
        bubble.setBackgroundResource(isUser ? R.drawable.bg_bubble_user : R.drawable.bg_bubble_ai);

        bubble.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(MainActivity.this, "מקריא שוב...", Toast.LENGTH_SHORT).show();
                sendMessageToCall(text);
            }
        });

        row.addView(bubble);
        chatContainer.addView(row);

        scrollView.post(new Runnable() {
            @Override
            public void run() {
                scrollView.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (sttEngine != null) {
            sttEngine.stopListening();
        }
        super.onDestroy();
    }
}
