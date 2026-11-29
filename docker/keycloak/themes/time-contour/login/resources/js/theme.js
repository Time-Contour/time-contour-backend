(() => {
  const root = document.documentElement;
  let theme = "dark";
  try {
    theme =
      localStorage.getItem("time-contour:theme") === "light" ? "light" : "dark";
  } catch {
    /* Browser storage may be disabled. */
  }
  root.dataset.theme = theme;
  root.style.colorScheme = theme;
  document.addEventListener("DOMContentLoaded", () => {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "auth-theme-toggle";
    const render = () => {
      const label = theme === "dark" ? "Светлая тема" : "Тёмная тема";
      button.textContent = label;
      button.setAttribute(
        "aria-label",
        `Включить: ${label.toLocaleLowerCase("ru")}`,
      );
    };
    button.addEventListener("click", () => {
      theme = theme === "dark" ? "light" : "dark";
      root.dataset.theme = theme;
      root.style.colorScheme = theme;
      try {
        localStorage.setItem("time-contour:theme", theme);
      } catch {
        /* Apply without persistence. */
      }
      render();
    });
    render();
    document.body.prepend(button);
  });
})();

// Native disclosure preserves link navigation and keyboard access without a custom menu role.
document.addEventListener("keydown", (event) => {
  if (event.key !== "Escape") return;
  document.querySelectorAll(".auth-language[open]").forEach((menu) => {
    menu.open = false;
    menu.querySelector("summary")?.focus();
  });
});
document.addEventListener("click", (event) => {
  document.querySelectorAll(".auth-language[open]").forEach((menu) => {
    if (!menu.contains(event.target)) menu.open = false;
  });
});
document.addEventListener("focusin", (event) => {
  document.querySelectorAll(".auth-language[open]").forEach((menu) => {
    if (!menu.contains(event.target)) menu.open = false;
  });
});
