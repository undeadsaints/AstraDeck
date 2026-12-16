import type { Page } from "./data";

export interface PageProps {
  notify: (message: string) => void;
  onNavigate: (page: Page) => void;
}
