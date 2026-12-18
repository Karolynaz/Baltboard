package lt.klaviatura.advanced;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import androidx.annotation.NonNull;
import java.util.ArrayList;
import java.util.List;

/** Computes a word-level visual diff between original text and an AI rewrite. */
public final class TextDiffFormatter {

  private static final int MAX_LCS_TOKENS = 400;

  private TextDiffFormatter() {}

  @NonNull
  public static CharSequence formatDiff(
      @NonNull String original, @NonNull String rewritten, boolean isDay) {
    if (original.equals(rewritten)) {
      return rewritten;
    }
    final List<String> a = tokenize(original);
    final List<String> b = tokenize(rewritten);
    int prefixLen = 0;
    final int minLen = Math.min(a.size(), b.size());
    while (prefixLen < minLen && a.get(prefixLen).equals(b.get(prefixLen))) {
      prefixLen++;
    }
    int suffixLen = 0;
    while (suffixLen < minLen - prefixLen
        && a.get(a.size() - 1 - suffixLen).equals(b.get(b.size() - 1 - suffixLen))) {
      suffixLen++;
    }

    final int n = a.size() - prefixLen - suffixLen;
    final int m = b.size() - prefixLen - suffixLen;
    if (n > MAX_LCS_TOKENS || m > MAX_LCS_TOKENS) {
      return rewritten;
    }

    final int[][] dp = new int[n + 1][m + 1];
    for (int i = n - 1; i >= 0; i--) {
      for (int j = m - 1; j >= 0; j--) {
        if (a.get(prefixLen + i).equals(b.get(prefixLen + j))) {
          dp[i][j] = dp[i + 1][j + 1] + 1;
        } else {
          dp[i][j] = Math.max(dp[i + 1][j], dp[i][j + 1]);
        }
      }
    }

    final SpannableStringBuilder out = new SpannableStringBuilder();
    for (int p = 0; p < prefixLen; p++) {
      out.append(a.get(p));
    }
    final int delFg = isDay ? 0xffb3261e : 0xffff8a80;
    final int delBg = isDay ? 0x22b3261e : 0x33ff5252;
    final int addFg = isDay ? 0xff1b5e20 : 0xffa5d6a7;
    final int addBg = isDay ? 0x222e7d32 : 0x334caf50;

    int i = 0;
    int j = 0;
    while (i < n || j < m) {
      if (i < n && j < m && a.get(prefixLen + i).equals(b.get(prefixLen + j))) {
        out.append(a.get(prefixLen + i));
        i++;
        j++;
      } else if (i < n && (j == m || dp[i + 1][j] >= dp[i][j + 1])) {
        final String token = a.get(prefixLen + i++);
        final int start = out.length();
        out.append(token);
        if (!token.trim().isEmpty()) {
          final int end = out.length();
          out.setSpan(new StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
          out.setSpan(new ForegroundColorSpan(delFg), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
          out.setSpan(new BackgroundColorSpan(delBg), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
      } else {
        final String token = b.get(prefixLen + j++);
        final int start = out.length();
        out.append(token);
        if (!token.trim().isEmpty()) {
          final int end = out.length();
          out.setSpan(new ForegroundColorSpan(addFg), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
          out.setSpan(new BackgroundColorSpan(addBg), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
          out.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
      }
    }
    for (int s = a.size() - suffixLen; s < a.size(); s++) {
      out.append(a.get(s));
    }
    return out;
  }

  @NonNull
  static List<String> tokenize(@NonNull String text) {
    final List<String> tokens = new ArrayList<>();
    int i = 0;
    final int len = text.length();
    while (i < len) {
      final boolean ws = Character.isWhitespace(text.charAt(i));
      int end = i + 1;
      while (end < len && Character.isWhitespace(text.charAt(end)) == ws) {
        end++;
      }
      tokens.add(text.substring(i, end));
      i = end;
    }
    return tokens;
  }
}
