package app.controllers;

public class HomeController {

    private MainLayoutController mainLayoutController;

    public void setMainLayoutController(MainLayoutController controller) {
        this.mainLayoutController = controller;
    }

    public void goToGenerate() {
        if (mainLayoutController != null) {
            mainLayoutController.showGenerate();
        }
    }

    public void goToAnalyze() {
        if (mainLayoutController != null) {
            mainLayoutController.showAnalyze();
        }
    }
}


