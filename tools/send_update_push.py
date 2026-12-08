#!/usr/bin/env python3
"""Broadcast an 'update available' push to all installs via FCM HTTP v1.

Sends to an FCM topic that the app subscribes to. Authenticates with a Firebase
service-account key (never a legacy server key). Intended to run in CI on a
published GitHub release, or by hand.

Env:
  FCM_SERVICE_ACCOUNT_FILE  path to the service-account JSON (default: fcm-adminsdk.json)
  FCM_PROJECT_ID            Firebase project id (default: moviebox-android-43995)
  FCM_TOPIC                 topic to broadcast to (default: updates-phone)
  PUSH_TITLE / PUSH_BODY    notification text (optional)
"""
import json
import os
import sys
import urllib.request

import google.auth.transport.requests
from google.oauth2 import service_account

SCOPES = ["https://www.googleapis.com/auth/firebase.messaging"]


def access_token(sa_file):
    creds = service_account.Credentials.from_service_account_file(sa_file, scopes=SCOPES)
    creds.refresh(google.auth.transport.requests.Request())
    return creds.token


def send(project, topic, token, title, body):
    payload = {
        "message": {
            "topic": topic,
            "notification": {"title": title, "body": body},
            "android": {"priority": "high"},
            "data": {"type": "update"},
        }
    }
    request = urllib.request.Request(
        "https://fcm.googleapis.com/v1/projects/%s/messages:send" % project,
        data=json.dumps(payload).encode("utf-8"),
        method="POST",
        headers={
            "Authorization": "Bearer %s" % token,
            "Content-Type": "application/json",
        },
    )
    with urllib.request.urlopen(request) as response:
        print(response.status, response.read().decode("utf-8"))


def main():
    sa_file = os.environ.get("FCM_SERVICE_ACCOUNT_FILE", "fcm-adminsdk.json")
    project = os.environ.get("FCM_PROJECT_ID", "moviebox-android-43995")
    topic = os.environ.get("FCM_TOPIC", "updates-phone")
    title = os.environ.get("PUSH_TITLE", "MovieBox update available")
    body = os.environ.get("PUSH_BODY", "A new version is out. Open MovieBox to update.")
    if not os.path.exists(sa_file):
        sys.exit("Service account file not found: %s" % sa_file)
    send(project, topic, access_token(sa_file), title, body)


if __name__ == "__main__":
    main()
