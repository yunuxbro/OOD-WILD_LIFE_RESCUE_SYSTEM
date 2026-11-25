import model.*;

public class Main {
    public static void main(String[] args) {
        System.out.println("Urban Wildlife Rescue Coordination System");

        Animal bird = new Bird();
        Animal mammal = new Mammal();
        Animal reptile = new Reptile();

        System.out.println("Bird risk: " + bird.getRiskScore());
        System.out.println("Mammal risk: " + mammal.getRiskScore());
        System.out.println("Reptile risk: " + reptile.getRiskScore());


        
    }
}
