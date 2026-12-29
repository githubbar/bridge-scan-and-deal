package android.speech.tts;
import java.util.*;
public class TextToSpeech { public interface OnInitListener { void onInit(int i); } public TextToSpeech(android.content.Context c,OnInitListener l){} public int setLanguage(Locale l){return 0;} public int setSpeechRate(float f){return 0;} public int speak(CharSequence s,int q,android.os.Bundle b,String i){return 0;} public void shutdown(){} }
