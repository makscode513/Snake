import config.MyConfig;
import javafx.application.Application;
import javafx.stage.Stage;
import ui.MenuView;

public class Main extends Application {
    private MyConfig config;

    @Override
    public void start(Stage primaryStage) {
        config = new MyConfig();
        System.out.println("Application config loaded: " + config);
        new MenuView(primaryStage, config).show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}