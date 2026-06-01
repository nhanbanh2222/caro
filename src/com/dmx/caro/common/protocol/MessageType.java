package com.dmx.caro.common.protocol;

public enum MessageType {
    HELLO,
    SERVER_HELLO,
    KEY_EXCHANGE,
    KEY_ACK,
    REGISTER,
    REGISTER_RESULT,
    LOGIN,
    LOGIN_RESULT,
    PROFILE_UPDATE,
    FIND_MATCH,
    LEADERBOARD,
    LEADERBOARD_RESULT,
    SHOP_BUY,
    SHOP_BUY_RESULT,
    EQUIP,
    EQUIP_RESULT,
    REMATCH,
    REMATCH_RESULT,
    MATCH_FOUND,
    MOVE,
    CHAT,
    HEARTBEAT,
    GAME_STATE,
    GAME_OVER,
    ERROR
}
