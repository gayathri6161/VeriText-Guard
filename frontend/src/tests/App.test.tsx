import { render, screen, waitFor } from "@testing-library/react";
import App from "../App";

describe("VeriText Guard landing shell", () => {
  it("renders the VeriText Guard heading, auth links, and design notice", async () => {
    render(<App initialPath="/" />);

    expect(
      await screen.findByRole("heading", { name: /VeriText Guard/i })
    ).toBeInTheDocument();
    expect(screen.getByRole("note")).toHaveTextContent(/human review/i);

    await waitFor(() => {
      expect(
        screen.getByRole("button", { name: /Get Started/i })
      ).toBeInTheDocument();
    });
  });
});
