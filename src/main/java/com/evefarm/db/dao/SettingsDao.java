package com.evefarm.db.dao;

import com.evefarm.db.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public final class SettingsDao {

    public static final String LAF_THEME = "laf_theme";
    public static final String DEFAULT_LAF_THEME = "system";
    public static final String WINDOWS_CLASSIC_THEME = "windows-classic";
    public static final String PRICE_PROVIDER = "price_provider";
    public static final String JANICE_API_KEY = "janice_api_key";
    public static final String BACKUP_PASSWORD = "backup_password";
    public static final String DEFAULT_PRICE_MODE = "default_price_mode";
    public static final String HIDDEN_TABS = "hidden_tabs";
    public static final String TAB_ORDER = "tab_order";
    public static final String SUB_TAB_PREFIX = "sub_tab_";
    public static final String TRACKER_COMBINATIONS = "tracker_combinations";
    public static final String TRACKER_COMBINATION = "tracker_combination";
    public static final String FORECAST_VIEWS = "forecast_views";
    public static final String FORECAST_VIEW = "forecast_view";
    public static final String CHARACTER_GROUPS = "character_groups";
    public static final String CORPORATIONS_IN_GRAND_TOTAL = "corporations_in_grand_total";
    public static final String WINDOW_WIDTH = "window_width";
    public static final String WINDOW_HEIGHT = "window_height";
    public static final String WINDOW_MAXIMIZED = "window_maximized";
    public static final String LP_STORE_TARGET_ISK_PER_LP = "lp_store_target_isk_per_lp";
    public static final double DEFAULT_LP_STORE_TARGET_ISK_PER_LP = 500;
    public static final String LP_STORE_FAVORITE_CORPORATION_ID = "lp_store_favorite_corporation_id";
    public static final String GAMELOG_DIRECTORY = "gamelog_directory";
    public static final String EVE_SETTINGS_DIRECTORY = "eve_settings_directory";
    public static final String AGENTS_LAST_IMPORTED_AT = "agents_last_imported_at";
    public static final String NPC_CATALOG_IMPORTED_AT = "npc_catalog_imported_at";
    public static final String BACKUP_COPY_DIRECTORY = "backup_copy_directory";
    public static final String BELT_KILL_MILESTONE = "belt_kill_milestone";
    public static final String MAIN_CHARACTER_ID = "main_character_id";
    public static final String INDUSTRY_CHARACTER_ID = "industry_character_id";
    public static final String SELLING_CHARACTER_ID = "selling_character_id";
    public static final String UPDATE_AUTO_CHECK = "update_auto_check";
    public static final String UPDATE_SKIPPED_VERSION = "update_skipped_version";
    public static final String LAST_RUN_VERSION = "last_run_version";
    public static final String ABYSS_TIER = "abyss_tier";
    public static final String ABYSS_WEATHER = "abyss_weather";
    public static final String ABYSS_FLEET = "abyss_fleet";
    public static final String ABYSS_LOOT_PROMPT = "abyss_loot_prompt";
    public static final String ABYSS_AGGRO_VOICE = "abyss_aggro_voice";
    public static final String VOICE_VOLUME = "voice_volume";
    public static final String ORE_CATALOG_IMPORTED_AT = "ore_catalog_imported_at";
    public static final String MINING_VALUATION = "mining_valuation";
    public static final String MINING_REFINE_RATE = "mining_refine_rate";
    public static final String MINING_PERIOD = "mining_period";
    public static final String MINING_GROUP_BY = "mining_group_by";
    public static final String STANDINGS_DIVIDER = "standings_divider";
    public static final String SKILL_CATALOG_IMPORTED_AT = "skill_catalog_imported_at";
    public static final String ACCELERATOR_CATALOG_IMPORTED_AT = "accelerator_catalog_imported_at";
    public static final String INDUSTRY_CATALOG_IMPORTED_AT = "industry_catalog_imported_at";
    public static final String INDUSTRY_CATALOG_FORMAT = "industry_catalog_format";
    public static final String WHAT_TO_BUILD_SCOPE = "what_to_build_scope";
    public static final String WHAT_TO_BUILD_TECH = "what_to_build_tech";
    public static final String WHAT_TO_BUILD_CATEGORY = "what_to_build_category";
    public static final String INDUSTRY_BLUEPRINT = "industry_blueprint";
    public static final String INDUSTRY_SYSTEM = "industry_system";
    public static final String INDUSTRY_STRUCTURE = "industry_structure";
    public static final String INDUSTRY_RIGS = "industry_rigs_";
    public static final String INDUSTRY_REFINERY = "industry_refinery";
    public static final String INDUSTRY_FACILITY_TAX = "industry_facility_tax";
    public static final String INDUSTRY_BROKER_FEE = "industry_broker_fee";
    public static final String INDUSTRY_BROKER_FEE_TYPED = "industry_broker_fee_typed";
    public static final String INDUSTRY_BUILD_COMPONENTS = "industry_build_components";
    public static final String INDUSTRY_COMPONENT_ME = "industry_component_me";
    public static final String INDUSTRY_COMPONENT_TE = "industry_component_te";
    public static final String INDUSTRY_SURPLUS = "industry_surplus";
    public static final String INDUSTRY_STOCK = "industry_stock";
    public static final String STAR_MAP_IMPORTED_AT = "star_map_imported_at";
    public static final String STAR_MAP_LAYER = "star_map_layer";
    public static final String STAR_MAP_ROUTE = "star_map_route";
    public static final String STAR_MAP_ROUTE_HUBS = "star_map_route_hubs";
    public static final String STAR_MAP_AVOIDED = "star_map_avoided";
    public static final String STAR_MAP_CHARACTERS = "star_map_characters";
    public static final String STAR_MAP_WORMHOLES = "star_map_wormholes";
    public static final String STAR_MAP_SIDE_WIDTH = "star_map_side_width";
    public static final String STAR_MAP_FOLLOWED = "star_map_followed";
    public static final String STAR_MAP_OVERLAY = "star_map_overlay";
    public static final String JUMP_SHIPS_IMPORTED_AT = "jump_ships_imported_at";
    public static final String JUMP_SHIP = "jump_ship";
    public static final String JUMP_PILOT = "jump_pilot";
    public static final String JUMP_SKILLS = "jump_skills";
    public static final String JUMP_STOPS = "jump_stops";
    public static final String JUMP_ECONOMIZERS = "jump_economizers";
    public static final String JUMP_SKILLS_OPEN = "jump_skills_open";
    public static final String SKILLS_DIVIDER = "skills_divider";
    public static final String MISSION_REPORT_PERIOD = "mission_report_period";
    public static final String MISSION_REPORT_DIVIDER = "mission_report_stacked_split";
    public static final String ABYSS_CARGO_PREFIX = "abyss_cargo_";
    public static final String MARKET_ORDERS_SHOW_CLOSED = "market_orders_show_closed";
    public static final String NOTIFY_INDUSTRY_JOBS = "notify_industry_jobs";
    public static final String NOTIFY_OUTBID_ORDERS = "notify_outbid_orders";
    public static final String NOTIFY_SKILL_QUEUE = "notify_skill_queue";
    public static final String NOTIFY_CONTRACTS = "notify_contracts";
    public static final String NOTIFY_LP_TARGET = "notify_lp_target";
    public static final String UI_SOUNDS = "ui_sounds";
    public static final String UI_SOUND_VOLUME = "ui_sound_volume";
    public static final String ADD_WITH_CORPORATION = "add_with_corporation";

    private final Database database;

    public SettingsDao(Database database) {
        this.database = database;
    }

    public Optional<String> get(String key) {
        String sql = "SELECT value FROM app_settings WHERE key = ?";
        synchronized (database) {
            Connection connection = database.connection();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.ofNullable(rs.getString("value"));
                    }
                    return Optional.empty();
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to read setting " + key, e);
            }
        }
    }

    public String getOrDefault(String key, String defaultValue) {
        return get(key).orElse(defaultValue);
    }

    public int getInt(String key, int defaultValue) {
        return get(key).map(value -> {
            try {
                return Integer.parseInt(value.strip());
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }).orElse(defaultValue);
    }

    public double getDouble(String key, double defaultValue) {
        return get(key).map(value -> {
            try {
                double number = Double.parseDouble(value.strip());
                return Double.isFinite(number) ? number : defaultValue;
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }).orElse(defaultValue);
    }

    public <E extends Enum<E>> Optional<E> getEnum(String key, Class<E> type) {
        return get(key).flatMap(name -> {
            try {
                return Optional.of(Enum.valueOf(type, name));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        });
    }

    public void set(String key, String value) {
        String sql = """
                INSERT INTO app_settings(key, value) VALUES (?, ?)
                ON CONFLICT(key) DO UPDATE SET value = excluded.value
                """;
        synchronized (database) {
            Connection connection = database.connection();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, key);
                ps.setString(2, value);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to write setting " + key, e);
            }
        }
    }
}
