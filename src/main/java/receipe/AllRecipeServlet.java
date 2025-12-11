package receipe;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.json.JSONArray;
import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;


@WebServlet("/api/recipes")
public class AllRecipeServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	//initialisation
	 private static final String DB_URL = "jdbc:mysql://localhost:3306/recipe";
	 private static final String USER = "root";
	 private static final String PASS = "Mysqlp@ssw0rd";
	 private static final String JDBC_DRIVER = "com.mysql.cj.jdbc.Driver"; 
	 
	 
	 @Override
	    public void init() throws ServletException {
	        try {
	            Class.forName(JDBC_DRIVER);
	        } catch (ClassNotFoundException e) {
	            throw new ServletException("Failed to load JDBC Driver", e);
	        }
	    }
	
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
		
		setCORSHeader(response);
      
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();
        
        // default values to avoid errors
        int page = 1;
        int limit = 10;
        
       try {
           
            String pageParam = request.getParameter("page");
            if (pageParam != null) {
                page = Integer.parseInt(pageParam);
                if (page < 1) page = 1; // Ensure page is not negative/zero
            }
        } catch (NumberFormatException ignored) { /* use default 1 */ }

        try {
            //try to get the value else default 
            String limitParam = request.getParameter("limit");
            if (limitParam != null) {
                limit = Integer.parseInt(limitParam);
                if (limit < 1) limit = 10; // Ensure limit is not negative
            }
        } catch (NumberFormatException ignored) { /* use default 10 */ }
        
        //off set for pagination
        int offset = (page - 1) * limit; 
        
        String sql =  "SELECT * FROM receipedata ORDER BY rating DESC LIMIT ? OFFSET ?";

        JSONArray recipeData = new JSONArray();
        
        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
        	//add parameters 
            pstmt.setInt(1, limit); 
            pstmt.setInt(2, offset); 
            
            try (ResultSet rs = pstmt.executeQuery()) {
                
                // loop till end 
                while (rs.next()) {
                    JSONObject recipe = new JSONObject();
                    
                    // Add only the required fields (matching your example response)
                    recipe.put("title", rs.getString("title"));
                    recipe.put("cuisine", rs.getString("cuisine"));
                    recipe.put("rating", rs.getFloat("rating"));
                    recipe.put("total_time", rs.getLong("total_time"));
                    
                    // We map the database JSON string columns back into nested JSON objects/arrays
                    recipe.put("nutrients", new JSONObject(rs.getString("nutrients"))); 
                    recipe.put("ingredients", new JSONArray(rs.getString("ingredients")));
                    
                    recipeData.put(recipe);
                }
            }

        } catch (SQLException e) {
           
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR); 
            out.write("{\"error\": \"Database error during fetch: " + e.getMessage() + "\"}");
            e.printStackTrace();
            return;
        }

        // send to the front end 
        JSONObject responseObject = new JSONObject();
        responseObject.put("page", page);
        responseObject.put("limit", limit);
        responseObject.put("data", recipeData);
        
        out.write(responseObject.toString());
    }

	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
		
		setCORSHeader(response);
		doGet(request, response);
	}
	
	public static void setCORSHeader(HttpServletResponse response) {
		
		response.setHeader("Access-Control-Allow-Origin","http://localhost:4200");
		response.setHeader("Access-Control-Allow-Methods","POST,GET,OPTIONS");
		response.setHeader("Access-Control-Allow-Headers", "Content-Type");
		response.setHeader("Access-Control-Allow-Credentials", "true");
	}

}
