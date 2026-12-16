import { render, screen } from "@testing-library/react";
import App from "../App";

describe("VeriText Guard placeholder shell", () => {
  it("renders the VeriText Guard heading and foundation notice", () => {
    render(<App />);
    expect(
      screen.getByRole("heading", {
        name: /VeriText Guard/i
      })
    ).toBeInTheDocument();
    expect(screen.getByRole("note")).toHaveTextContent(/human review/i);
  });
});
