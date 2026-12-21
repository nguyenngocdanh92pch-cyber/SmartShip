class UserProfile {
  int? userId;
  String? fullName;
  String? phone;
  String? role;
  String? avatarUrl;
  String? defaultAddress;
  String? idCardImageUrl;
  String? idCardBackUrl;
  String? driverLicenseUrl;
  String? vehicleRegUrl;
  String? vehicleInfo;
  int? rewardPoints;
  int? totalOrders;
  String? tier;
  String? status;

  UserProfile({
    this.userId,
    this.fullName,
    this.phone,
    this.role,
    this.avatarUrl,
    this.defaultAddress,
    this.idCardImageUrl,
    this.idCardBackUrl,
    this.driverLicenseUrl,
    this.vehicleRegUrl,
    this.vehicleInfo,
    this.rewardPoints,
    this.totalOrders,
    this.tier,
    this.status,
  });

  factory UserProfile.fromJson(Map<String, dynamic> json) {
    return UserProfile(
      userId: (json['userId'] as num?)?.toInt(),
      fullName: json['fullName']?.toString(),
      phone: json['phone']?.toString(),
      role: json['role']?.toString(),
      avatarUrl: json['avatarUrl']?.toString(),
      defaultAddress: json['defaultAddress']?.toString(),
      idCardImageUrl: json['idCardImageUrl']?.toString(),
      idCardBackUrl: json['idCardBackUrl']?.toString(),
      driverLicenseUrl: json['driverLicenseUrl']?.toString(),
      vehicleRegUrl: json['vehicleRegUrl']?.toString(),
      vehicleInfo: json['vehicleInfo']?.toString(),
      rewardPoints: (json['rewardPoints'] as num?)?.toInt() ?? 0,
      totalOrders: (json['totalOrders'] as num?)?.toInt() ?? 0,
      tier: json['tier']?.toString() ?? 'BRONZE',
      status: json['status']?.toString(),
    );
  }

  /// Payload strictly matching backend `UpdateProfileRequest` in `user-service`.
  Map<String, dynamic> toUpdateRequestJson() {
    final map = <String, dynamic>{};
    if (fullName != null && fullName!.trim().isNotEmpty) {
      map['fullName'] = fullName!.trim();
    }
    if (phone != null && phone!.trim().isNotEmpty) {
      map['phone'] = phone!.trim();
    }
    if (defaultAddress != null) {
      map['defaultAddress'] = defaultAddress!.trim();
    }
    if (avatarUrl != null && avatarUrl!.startsWith('https://')) {
      map['avatarUrl'] = avatarUrl!.trim();
    }
    if (vehicleInfo != null) {
      map['vehicleInfo'] = vehicleInfo!.trim();
    }
    return map;
  }

  Map<String, dynamic> toJson() {
    return {
      'userId': userId,
      'fullName': fullName,
      'phone': phone,
      'role': role,
      'avatarUrl': avatarUrl,
      'defaultAddress': defaultAddress,
      'idCardImageUrl': idCardImageUrl,
      'idCardBackUrl': idCardBackUrl,
      'driverLicenseUrl': driverLicenseUrl,
      'vehicleRegUrl': vehicleRegUrl,
      'vehicleInfo': vehicleInfo,
      'rewardPoints': rewardPoints,
      'totalOrders': totalOrders,
      'tier': tier,
      'status': status,
    };
  }
}
