import Foundation

/// A single feature flag as returned by the Flagpole API.
public struct FeatureFlag: Sendable, Equatable {
    /// The flag's database id (`_id` in the API payload).
    public let id: String

    /// The unique flag key used with ``FlagpoleClient/isEnabled(_:)``.
    public let name: String

    public let description: String

    /// Whether the flag is switched on. This is the raw value — prefer
    /// ``FlagpoleClient/isEnabled(_:)``, which also applies environment targeting.
    public let isEnabled: Bool

    public let project: String
    public let organization: String

    /// Targeting rules (percentage rollouts, user rules, …). Shape is
    /// intentionally loose; read specific keys as needed.
    public let conditions: [String: JSONValue]

    /// Environments this flag applies to. An empty list means "all".
    public let environments: [String]

    public let createdAt: Date?
    public let updatedAt: Date?

    public init(
        id: String,
        name: String,
        description: String = "",
        isEnabled: Bool,
        project: String = "",
        organization: String = "",
        conditions: [String: JSONValue] = [:],
        environments: [String] = [],
        createdAt: Date? = nil,
        updatedAt: Date? = nil
    ) {
        self.id = id
        self.name = name
        self.description = description
        self.isEnabled = isEnabled
        self.project = project
        self.organization = organization
        self.conditions = conditions
        self.environments = environments
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}

extension FeatureFlag: Decodable {
    private enum CodingKeys: String, CodingKey {
        case underscoreID = "_id"
        case id
        case name
        case description
        case isEnabled
        case project
        case organization
        case conditions
        case environments
        case createdAt
        case updatedAt
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)

        let underscoreID = try? container.decode(String.self, forKey: .underscoreID)
        let plainID = try? container.decode(String.self, forKey: .id)
        id = underscoreID ?? plainID ?? ""

        name = (try? container.decode(String.self, forKey: .name)) ?? ""
        description = (try? container.decode(String.self, forKey: .description)) ?? ""
        isEnabled = (try? container.decode(Bool.self, forKey: .isEnabled)) ?? false
        project = (try? container.decode(String.self, forKey: .project)) ?? ""
        organization = (try? container.decode(String.self, forKey: .organization)) ?? ""
        conditions = (try? container.decode([String: JSONValue].self, forKey: .conditions)) ?? [:]
        environments = (try? container.decode([String].self, forKey: .environments)) ?? []
        createdAt = FeatureFlag.parseDate(try? container.decode(String.self, forKey: .createdAt))
        updatedAt = FeatureFlag.parseDate(try? container.decode(String.self, forKey: .updatedAt))
    }

    private static let isoWithFractionalSeconds: ISO8601DateFormatter = {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return formatter
    }()

    private static let iso: ISO8601DateFormatter = {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime]
        return formatter
    }()

    static func parseDate(_ value: String?) -> Date? {
        guard let value, !value.isEmpty else { return nil }
        return isoWithFractionalSeconds.date(from: value) ?? iso.date(from: value)
    }
}
