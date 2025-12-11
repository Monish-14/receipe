package receipe;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// Maps to the URL: /api/recipes/search
@WebServlet("/api/recipes/search")
public class SearchServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private static final String DB_URL = "jdbc:mysql://localhost:3306/recipe";
    private static final String USER = "root";
    private static final String PASS = "Mysqlp@ssw0rd";
    private static final String JDBC_DRIVER = "com.mysql.cj.jdbc.Driver"; 
    private static final String TABLE_NAME = "receipedata"; // Ensure correct table name
    
    // Load the driver once
    @Override
    public void init() throws ServletException {
        try {
            Class.forName(JDBC_DRIVER);
        } catch (ClassNotFoundException e) {
            throw new ServletException("Failed to load JDBC Driver", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException 
    {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();

        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS)) {
            
        	//initialisation
            String title = request.getParameter("title");
            String cuisine = request.getParameter("cuisine");
            // Range filters follow format: operator + value (e.g., <=400, >=4.5)
            String caloriesFilter = request.getParameter("calories"); 
            String ratingFilter = request.getParameter("rating");   
            String totalTimeFilter = request.getParameter("total_time"); 
            
           //dynamic query to match search
            StringBuilder sqlBuilder = new StringBuilder("SELECT * FROM " + TABLE_NAME + " WHERE 1=1");
            List<Object> parameters = new ArrayList<>();
            
            
            if (title != null && !title.isEmpty()) {
                sqlBuilder.append(" AND title LIKE ?");
                parameters.add("%" + title + "%");
            }
            if (cuisine != null && !cuisine.isEmpty()) {
                sqlBuilder.append(" AND cuisine = ?");
                parameters.add(cuisine); 
            }
            
            // appending the range 
            appendRangeQuery(sqlBuilder, parameters, "calories", caloriesFilter);
            appendRangeQuery(sqlBuilder, parameters, "rating", ratingFilter);
            appendRangeQuery(sqlBuilder, parameters, "total_time", totalTimeFilter);
            
            // sort
            sqlBuilder.append(" ORDER BY rating DESC"); 

            
            try (PreparedStatement pstmt = conn.prepareStatement(sqlBuilder.toString())) {
                
                // Set the dynamic parameters
                for (int i = 0; i < parameters.size(); i++) {
                    pstmt.setObject(i + 1, parameters.get(i));
                }

                JSONArray recipeData = new JSONArray();
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        
                        JSONObject recipe = new JSONObject();
                        recipe.put("title", rs.getString("title"));
                        recipe.put("cuisine", rs.getString("cuisine"));
                        recipe.put("rating", rs.getFloat("rating"));
                        recipe.put("total_time", rs.getLong("total_time"));
                        // Map JSON string columns
                        recipe.put("nutrients", new JSONObject(rs.getString("nutrients"))); 
                        recipe.put("ingredients", new JSONArray(rs.getString("ingredients")));
                        
                        recipeData.put(recipe);
                    }
                }
                
                // to front end 
                JSONObject responseObject = new JSONObject();
                responseObject.put("results_count", recipeData.length());
                responseObject.put("data", recipeData);
                out.write(responseObject.toString());
            }

        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR); 
            out.write("{\"error\": \"Search error: " + e.getMessage() + "\"}");
            e.printStackTrace();
        }
    }
    
 
    private void appendRangeQuery(StringBuilder sqlBuilder, List<Object> parameters, String field, String filter) {
        if (filter != null && filter.length() >= 3) {
            
            String operator = filter.substring(0, 2); 
            String valueStr = filter.substring(2);
            
            if (operator.equals("==")) operator = "=";
            if (!operator.matches("<=|>=|=|>|<")) return; 

            String columnExpression;
            if (field.equals("calories")) {
                columnExpression = "CAST(REPLACE(JSON_UNQUOTE(JSON_EXTRACT(nutrients, '$.calories')), ' kcal', '') AS SIGNED)";
            } else {
                columnExpression = field;
            }

            //sql query
            sqlBuilder.append(" AND ").append(columnExpression).append(" ").append(operator).append(" ?");

            try {
                
                if (field.equals("rating")) {
                    parameters.add(Float.parseFloat(valueStr));
                } else {
                    parameters.add(Long.parseLong(valueStr)); 
                }
            } catch (NumberFormatException ignored) {
                if (!parameters.isEmpty()) {
                    parameters.removeLast();
                }
            }
        }
    }
}