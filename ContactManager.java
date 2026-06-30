import java.io.*;
import java.util.*;

class Contact {
    String name;
    String phone;
    String email;

    Contact(String name, String phone, String email) {
        this.name = name;
        this.phone = phone;
        this.email = email;
    }

    @Override
    public String toString() {
        return name + "," + phone + "," + email;
    }
}

public class ContactManager {
    static ArrayList<Contact> contacts = new ArrayList<>();
    static final String FILE_NAME = "contacts.txt";

    public static void loadContacts() {
        try {
            File file = new File(FILE_NAME);
            if (!file.exists()) return;

            Scanner fileScanner = new Scanner(file);
            while (fileScanner.hasNextLine()) {
                String line = fileScanner.nextLine();
                String[] data = line.split(",");
                if (data.length == 3) {
                    contacts.add(new Contact(data[0], data[1], data[2]));
                }
            }
            fileScanner.close();
        } catch (Exception e) {
            System.out.println("Error loading contacts.");
        }
    }

    public static void saveContacts() {
        try {
            PrintWriter writer = new PrintWriter(FILE_NAME);
            for (Contact c : contacts) {
                writer.println(c);
            }
            writer.close();
        } catch (Exception e) {
            System.out.println("Error saving contacts.");
        }
    }

    public static void addContact(Scanner sc) {
        System.out.print("Enter Name: ");
        String name = sc.nextLine();

        System.out.print("Enter Phone: ");
        String phone = sc.nextLine();

        System.out.print("Enter Email: ");
        String email = sc.nextLine();

        contacts.add(new Contact(name, phone, email));
        saveContacts();
        System.out.println("Contact added successfully!");
    }

    public static void viewContacts() {
        if (contacts.isEmpty()) {
            System.out.println("No contacts found.");
            return;
        }

        for (int i = 0; i < contacts.size(); i++) {
            Contact c = contacts.get(i);
            System.out.println((i + 1) + ". Name: " + c.name +
                    ", Phone: " + c.phone +
                    ", Email: " + c.email);
        }
    }

    public static void editContact(Scanner sc) {
        viewContacts();
        if (contacts.isEmpty()) return;

        System.out.print("Enter contact number to edit: ");
        int index = sc.nextInt() - 1;
        sc.nextLine();

        if (index >= 0 && index < contacts.size()) {
            Contact c = contacts.get(index);

            System.out.print("New Name: ");
            c.name = sc.nextLine();

            System.out.print("New Phone: ");
            c.phone = sc.nextLine();

            System.out.print("New Email: ");
            c.email = sc.nextLine();

            saveContacts();
            System.out.println("Contact updated!");
        } else {
            System.out.println("Invalid contact number.");
        }
    }

    public static void deleteContact(Scanner sc) {
        viewContacts();
        if (contacts.isEmpty()) return;

        System.out.print("Enter contact number to delete: ");
        int index = sc.nextInt() - 1;
        sc.nextLine();

        if (index >= 0 && index < contacts.size()) {
            contacts.remove(index);
            saveContacts();
            System.out.println("Contact deleted!");
        } else {
            System.out.println("Invalid contact number.");
        }
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        loadContacts();

        int choice;

        do {
            System.out.println("\n=== Contact Management System ===");
            System.out.println("1. Add Contact");
            System.out.println("2. View Contacts");
            System.out.println("3. Edit Contact");
            System.out.println("4. Delete Contact");
            System.out.println("5. Exit");
            System.out.print("Enter choice: ");

            choice = sc.nextInt();
            sc.nextLine();

            switch (choice) {
                case 1:
                    addContact(sc);
                    break;
                case 2:
                    viewContacts();
                    break;
                case 3:
                    editContact(sc);
                    break;
                case 4:
                    deleteContact(sc);
                    break;
                case 5:
                    System.out.println("Exiting...");
                    break;
                default:
                    System.out.println("Invalid choice.");
            }
        } while (choice != 5);

        sc.close();
    }
}