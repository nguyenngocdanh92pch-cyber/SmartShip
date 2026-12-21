import 'package:firebase_auth/firebase_auth.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:flutter/foundation.dart';
import 'api_service.dart';

/// Bridges SmartShip JWT authentication with Firebase Auth Custom Tokens so
/// Firestore Security Rules can verify `request.auth.uid == userId`.
class FirebaseAuthBridge {
  /// Optional override for unit/widget tests to avoid touching Firebase SDK.
  @visibleForTesting
  static Future<bool> Function()? signInOverride;

  @visibleForTesting
  static Future<void> Function()? signOutOverride;

  /// Fetches a Firebase Custom Token from `POST /auth/firebase-token` and signs
  /// in with `FirebaseAuth.instance.signInWithCustomToken`.
  ///
  /// Returns `true` if Firebase sign-in succeeded; safely returns `false` if
  /// Firebase is not initialized (e.g. unit tests or local dev without
  /// credentials) so the primary SmartShip login flow is never blocked.
  static Future<bool> signInWithBackendToken() async {
    if (signInOverride != null) {
      return signInOverride!();
    }
    try {
      if (Firebase.apps.isEmpty) {
        return false;
      }
      final customToken = await ApiService.fetchFirebaseCustomToken();
      if (customToken == null || customToken.isEmpty) {
        return false;
      }
      await FirebaseAuth.instance.signInWithCustomToken(customToken);
      return true;
    } catch (e) {
      debugPrint('Firebase custom token sign-in skipped/failed: $e');
      return false;
    }
  }

  /// Signs out from Firebase Auth if Firebase is initialized.
  static Future<void> signOut() async {
    if (signOutOverride != null) {
      await signOutOverride!();
      return;
    }
    try {
      if (Firebase.apps.isEmpty) {
        return;
      }
      await FirebaseAuth.instance.signOut();
    } catch (e) {
      debugPrint('Firebase sign-out warning: $e');
    }
  }
}
