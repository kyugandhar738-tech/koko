export interface AuthSession {
  token: string;
  ownerId: string;
  restaurantId: string;
  slug: string;
}

export interface RestaurantProfile {
  id: string;
  slug: string;
  publicUrl: string;
  name: string;
  logoUrl: string | null;
  address: string | null;
  phone: string | null;
  openingHours: string | null;
  timezone: string;
  dayResetTime: string; // HH:mm:ss
}

export interface Category {
  id: string;
  name: string;
  displayOrder: number;
}

export interface OwnerItem {
  id: string;
  categoryId: string;
  name: string;
  description: string | null;
  priceInr: number;
  veg: boolean;
  photoUrl: string | null;
  displayOrder: number;
  unavailableOn: string | null;
  droppedToday: boolean;
}

export interface OwnerItemsOverview {
  businessDate: string;
  dayResetTime: string;
  timezone: string;
  categories: Category[];
  items: OwnerItem[];
}

export interface PublicRestaurantInfo {
  slug: string;
  name: string;
  logoUrl: string | null;
  address: string | null;
  phone: string | null;
  openingHours: string | null;
  timezone: string;
  dayResetTime: string;
}

export interface PublicItem {
  id: string;
  categoryId: string;
  name: string;
  description: string | null;
  priceInr: number;
  veg: boolean;
  photoUrl: string | null;
  displayOrder: number;
}

export interface PublicMenu {
  restaurant: PublicRestaurantInfo;
  businessDate: string;
  nextResetAt: string;
  categories: Category[];
  items: PublicItem[];
}
