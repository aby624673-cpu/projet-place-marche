package com.placemarche;

import com.placemarche.util.DatabaseUtil;
import java.sql.Connection;

public class App {
    public static void main(String[] args) {
        try (Connection conn = DatabaseUtil.getConnection()) {
            System.out.println("CONNEXION OK !");
        } catch (Exception e) {
            System.out.println("ECHEC CONNEXION : " + e.getMessage());
            e.printStackTrace();
        }
    }
}