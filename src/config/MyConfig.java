package config;

import java.io.*;
import java.util.Properties;

public class MyConfig {
    private int width = 20;
    private int height = 20;
    private int foodStatic = 1;
    private int stateDelayMs = 1000;

    private Properties configProperties;
    private String configFilePath;

    public MyConfig() {
        loadConfigFromFile();
    }

    public MyConfig(String configFilePath) {
        this.configFilePath = configFilePath;
        loadConfigFromFile();
    }

    public MyConfig(int width, int height, int foodStatic, int stateDelayMs) {
        loadConfigFromFile();
        applyParameters(width, height, foodStatic, stateDelayMs);
    }

    private void loadConfigFromFile() {
        configProperties = new Properties();
        System.out.println("Working directory: " + System.getProperty("user.dir"));
        System.out.println("ClassLoader: " + getClass().getClassLoader());

        try {
            InputStream inputStream = getConfigInputStream();
            if (inputStream != null) {
                System.out.println("Successfully obtained input stream");
                configProperties.load(inputStream);
                applyConfigProperties();
                System.out.println("Configuration loaded from: " + getConfigSource());
            } else {
                System.out.println("Config file not found, using defaults");
                loadDefaultConfig();
            }
        } catch (IOException e) {
            System.out.println("Error loading config file: " + e.getMessage() + ", using defaults");
            loadDefaultConfig();
        }
    }

    private InputStream getConfigInputStream() {
        if (configFilePath != null) {
            try {
                System.out.println("Trying custom path: " + configFilePath);
                return new FileInputStream(configFilePath);
            } catch (FileNotFoundException e) {
                System.out.println("Custom config file not found: " + configFilePath);
            }
        }

        String[] resourcePaths = {
                "configuration.properties",
                "resource/configuration.properties"
        };

        for (String path : resourcePaths) {
            InputStream resourceStream = getClass().getClassLoader().getResourceAsStream(path);
            if (resourceStream != null) {
                System.out.println("Found in resources: " + path);
                return resourceStream;
            }
        }
        String[] filePaths = {
                "src/resource/configuration.properties",
                "resource/configuration.properties",
                "configuration.properties"
        };

        for (String path : filePaths) {
            File file = new File("src/resource/configuration.properties");
            if (file.exists()) {
                try {
                    System.out.println("Found in filesystem: " + file.getAbsolutePath());
                    return new FileInputStream(file);
                } catch (FileNotFoundException e) {
                }
            }
        }

        System.out.println("Config file not found in any location");
        return null;
    }

    private void applyConfigProperties() {
        this.width = getIntProperty("game.width", width, 10, 100);
        this.height = getIntProperty("game.height", height, 10, 100);
        this.foodStatic = getIntProperty("game.food_static", foodStatic, 0, 100);
        this.stateDelayMs = getIntProperty("game.state_delay_ms", stateDelayMs, 100, 3000);
    }

    private void applyParameters(int width, int height, int foodStatic, int stateDelayMs) {
        if (isValidDimension(width)) this.width = width;
        if (isValidDimension(height)) this.height = height;
        if (isValidFoodStatic(foodStatic)) this.foodStatic = foodStatic;
        if (isValidStateDelay(stateDelayMs)) this.stateDelayMs = stateDelayMs;
    }

    private void loadDefaultConfig() {
        System.out.println("Using default configuration");
    }

    private boolean isValidDimension(int value) {
        return value >= 10 && value <= 100;
    }

    private boolean isValidFoodStatic(int value) {
        return value >= 0 && value <= 100;
    }

    private boolean isValidStateDelay(int value) {
        return value >= 100 && value <= 3000;
    }

    private int getIntProperty(String key, int defaultValue, int min, int max) {
        try {
            String value = configProperties.getProperty(key);
            if (value != null) {
                int intValue = Integer.parseInt(value.trim());
                if (intValue >= min && intValue <= max) {
                    return intValue;
                } else {
                    System.out.println("Value out of range for " + key + ": " + intValue +
                            ", expected [" + min + "-" + max + "], using default: " + defaultValue);
                }
            }
        } catch (NumberFormatException e) {
            System.out.println("Invalid integer value for " + key + ", using default: " + defaultValue);
        }
        return defaultValue;
    }

    private String getConfigSource() {
        if (configFilePath != null) {
            return configFilePath;
        }

        if (configProperties != null && !configProperties.isEmpty()) {
            return "resource/configuration.properties (from classpath)";
        }

        return "default values";
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getFoodStatic() { return foodStatic; }
    public int getStateDelayMs() { return stateDelayMs; }

    public void setWidth(int width) {
        if (isValidDimension(width)) this.width = width;
    }

    public void setHeight(int height) {
        if (isValidDimension(height)) this.height = height;
    }

    public void setFoodStatic(int foodStatic) {
        if (isValidFoodStatic(foodStatic)) this.foodStatic = foodStatic;
    }

    public void setStateDelayMs(int stateDelayMs) {
        if (isValidStateDelay(stateDelayMs)) this.stateDelayMs = stateDelayMs;
    }

    @Override
    public String toString() {
        return String.format("GameConfig{width=%d, height=%d, foodStatic=%d, stateDelayMs=%d, source=%s}",
                width, height, foodStatic, stateDelayMs, getConfigSource());
    }
}