import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

public class TemperatureConverter extends JFrame implements ActionListener {

    JTextField inputField;
    JComboBox<String> unitBox;
    JTextArea resultArea;
    JButton convertButton;

    public TemperatureConverter() {
        setTitle("Temperature Converter");
        setSize(400, 300);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new FlowLayout());

        add(new JLabel("Enter Temperature:"));
        inputField = new JTextField(15);
        add(inputField);

        String[] units = {"Celsius", "Fahrenheit", "Kelvin"};
        unitBox = new JComboBox<>(units);
        add(unitBox);

        convertButton = new JButton("Convert");
        convertButton.addActionListener(this);
        add(convertButton);

        resultArea = new JTextArea(8, 30);
        resultArea.setEditable(false);
        add(new JScrollPane(resultArea));

        setVisible(true);
    }

    public void actionPerformed(ActionEvent e) {
        try {
            double temp = Double.parseDouble(inputField.getText());
            String unit = (String) unitBox.getSelectedItem();

            double c, f, k;

            if (unit.equals("Celsius")) {
                c = temp;
                f = (c * 9 / 5) + 32;
                k = c + 273.15;

                resultArea.setText("Celsius: " + c +
                        "\nFahrenheit: " + f +
                        "\nKelvin: " + k);

            } else if (unit.equals("Fahrenheit")) {
                f = temp;
                c = (f - 32) * 5 / 9;
                k = c + 273.15;

                resultArea.setText("Fahrenheit: " + f +
                        "\nCelsius: " + c +
                        "\nKelvin: " + k);

            } else {
                k = temp;
                c = k - 273.15;
                f = (c * 9 / 5) + 32;

                resultArea.setText("Kelvin: " + k +
                        "\nCelsius: " + c +
                        "\nFahrenheit: " + f);
            }

        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Please enter a valid number.");
        }
    }

    public static void main(String[] args) {
        new TemperatureConverter();
    }
}