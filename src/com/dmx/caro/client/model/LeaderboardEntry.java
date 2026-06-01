package com.dmx.caro.client.model;

/** Mot dong trong bang xep hang hien thi tren client. */
public record LeaderboardEntry(int rank, String displayName, int score, int wins, int losses) {
}
