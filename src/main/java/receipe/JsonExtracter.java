package receipe;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.FileReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Types;

public class JsonExtracter {

    // --- Database Connection Details (Replace with your actual values!) ---
    private static final String DB_URL = "jdbc:mysql://localhost:3306/recipe";
    private static final String USER = "root";
    private static final String PASS = "Mysqlp@ssw0rd";
    private static final String JDBC_DRIVER = "com.mysql.cj.jdbc.Driver"; 
    private static final String JSON_FILE_PATH = "D:\\eclipse-workspace\\receipe\\US_recipes_null.json";

    public static void main(String[] args) {
   
        try {
            System.out.println("Attempting to load JDBC Driver...");
            Class.forName(JDBC_DRIVER); 
            System.out.println("Driver loaded successfully. Starting insertion...");
        } catch (ClassNotFoundException e) {
            System.err.println("ERROR: MySQL JDBC Driver not found! Check your project dependencies/libraries.");
            return;
        }

        insertData();
    }

    public static void insertData() {
        // 1. Load the JSON file using FileReader
        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS);
             FileReader reader = new FileReader(JSON_FILE_PATH)) {

            // The data starts as a single top-level JSON Object with keys "0", "1", etc.
            JSONObject fullData = new JSONObject(new JSONTokener(reader));
            
            String sql = "INSERT INTO receipeData (title, cuisine, description, url, rating, prep_time, cook_time, total_time, serves, continent, country_state, ingredients, nutrients) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            
            // 2. Prepare the SQL statement outside the loop
            PreparedStatement pstmt = conn.prepareStatement(sql);

            // 3. Iterate through all recipe objects ("0", "1", "2", ...)
            for (String key : fullData.keySet()) {
                JSONObject recipe = fullData.getJSONObject(key);
                
                
                // For BIGINT (like time fields)
                Long prepTime = handleLong(recipe.opt("prep_time"));
                Long cookTime = handleLong(recipe.opt("cook_time"));
                Long totalTime = handleLong(recipe.opt("total_time"));
                
                // For FLOAT (like rating)
                Float rating = handleFloat(recipe.opt("rating"));
                
                JSONArray ingredientsArray = recipe.optJSONArray("ingredients");
                String ingredientsJsonString = (ingredientsArray != null) ? ingredientsArray.toString() : null;
                
                JSONObject nutrientsObject = recipe.optJSONObject("nutrients");
                String nutrientsJsonString = (nutrientsObject != null) ? nutrientsObject.toString() : null;


                // --- 4. Set Values in PreparedStatement ---
                int i = 1;
                pstmt.setString(i++, recipe.optString("title", null));
                pstmt.setString(i++, recipe.optString("cuisine", null));
                pstmt.setString(i++, recipe.optString("description", null));
                pstmt.setString(i++, recipe.optString("URL", null));
                
                // Set Float (Rating) - Handles NULL/NaN
                if (rating == null) {
                    pstmt.setNull(i++, Types.FLOAT);
                } else {
                    pstmt.setFloat(i++, rating);
                }

                // Set BIGINT (Time fields) - Handles NULL/NaN
                if (prepTime == null) {
                    pstmt.setNull(i++, Types.BIGINT);
                } else {
                    pstmt.setLong(i++, prepTime);
                }
                if (cookTime == null) {
                    pstmt.setNull(i++, Types.BIGINT);
                } else {
                    pstmt.setLong(i++, cookTime);
                }
                if (totalTime == null) {
                    pstmt.setNull(i++, Types.BIGINT);
                } else {
                    pstmt.setLong(i++, totalTime);
                }

                pstmt.setString(i++, recipe.optString("serves", null));
                pstmt.setString(i++, recipe.optString("Contient", null));
                pstmt.setString(i++, recipe.optString("Country_State", null));

                // Set the potentially NULL JSON/TEXT strings
                if (ingredientsJsonString == null) {
                    pstmt.setNull(i++, Types.LONGVARCHAR); // Use a fitting type for TEXT/JSON
                } else {
                    pstmt.setString(i++, ingredientsJsonString);
                }
                
                if (nutrientsJsonString == null) {
                    pstmt.setNull(i++, Types.LONGVARCHAR); 
                } else {
                    pstmt.setString(i++, nutrientsJsonString);
                }

                // Add to batch for efficiency
                pstmt.addBatch();
            }
            
            // 5. Execute Batch Insert
            int[] results = pstmt.executeBatch();
            System.out.println("Successfully inserted " + results.length + " recipes!");

        } catch (Exception e) {
            System.err.println("Error during data insertion: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    // --- Helper for NaN/Null Cleaning (The "Catch" Handling) ---
    
    // FIX 1: Made static
    private static Long handleLong(Object value) {
        if (value == null || JSONObject.NULL.equals(value) || "NaN".equals(value)) {
            return null;
        }
        // Try to convert to Long, handle if the value is a float (e.g., 100.0)
        try {
             if (value instanceof Number) {
                return ((Number) value).longValue();
            }
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return null; 
        }
    }

    // FIX 1: Made static
    private static Float handleFloat(Object value) {
        if (value == null || JSONObject.NULL.equals(value) || "NaN".equals(value)) {
            return null;
        }
        // Try to convert to Float
        try {
            if (value instanceof Number) {
                return ((Number) value).floatValue();
            }
            return Float.parseFloat(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}